"""
計算 RSI(14)、KD(9,3,3)、MACD(12,26,9)，upsert 進 stock_daily_indicators。

MA / N 日高低 / 均量 / 報酬率由 Java 每日 ETL (StockIndicatorDao) 用 SQL 計算，
本腳本只負責「遞迴型」指標（SQL 視窗函數算不了），兩邊只更新各自的欄位，執行順序不拘。

用法（在 crawler_service 目錄下）：
  python calc_indicators.py 20261211              只寫入該交易日
  python calc_indicators.py 20260101 20261211     回補區間（含頭尾）
  python calc_indicators.py 20261211 --dry-run    只計算、不寫入 DB（印出摘要與 2330 的結果）
  python calc_indicators.py --self-test           不連 DB，用模擬資料檢查計算邏輯

連線設定由 config.py 從環境變數 / 根目錄 .env 讀取（與其他爬蟲腳本相同）。
最後一行輸出 JSON，供 Java ProcessBuilder 讀取（與 sync_stock_master.py 相同慣例）。
"""
import json
import re
import sys
from datetime import datetime

import numpy as np
import pandas as pd
from sqlalchemy import create_engine, text

import config

# EMA 類指標需要暖機：往前多抓 400 個日曆日（約 270 個交易日），讓數值收斂到與看盤軟體一致
WARMUP_DAYS = 400

# 歷史資料筆數不足時不輸出（避免新上市股票算出不穩定的數值）
MIN_ROWS = {
    'rsi14': 15,      # 14 日變動 + 1
    'kd': 9,          # 9 日 RSV
    'macd': 35,       # 26 日 EMA + 9 日 DEA
}

TARGET_TABLE = 'stock_daily_indicators'
TMP_TABLE = 'tmp_stock_indicators'

INDICATOR_COLS = ['rsi14', 'k9', 'd9', 'macd_dif', 'macd_dea', 'macd_hist']

# 與 Java 端共用同一張表；IF NOT EXISTS，誰先跑都會建好
CREATE_TABLE_SQL = f"""
CREATE TABLE IF NOT EXISTS {TARGET_TABLE} (
    trade_date      DATE          NOT NULL,
    stock_id        VARCHAR(10)   NOT NULL,
    ma5             DECIMAL(10,2),
    ma20            DECIMAL(10,2),
    ma60            DECIMAL(10,2),
    high_20d        DECIMAL(10,2),
    low_20d         DECIMAL(10,2),
    vol_avg5        BIGINT,
    return_5d_pct   DECIMAL(10,2),
    return_20d_pct  DECIMAL(10,2),
    rsi14           DECIMAL(6,2),
    k9              DECIMAL(6,2),
    d9              DECIMAL(6,2),
    macd_dif        DECIMAL(10,4),
    macd_dea        DECIMAL(10,4),
    macd_hist       DECIMAL(10,4),
    updated_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (trade_date, stock_id),
    INDEX idx_stock_date (stock_id, trade_date)
)
"""

# 舊版表（只有 MA 類欄位）缺少的欄位會自動補上
INDICATOR_COL_DDL = {
    'rsi14':     'DECIMAL(6,2)',
    'k9':        'DECIMAL(6,2)',
    'd9':        'DECIMAL(6,2)',
    'macd_dif':  'DECIMAL(10,4)',
    'macd_dea':  'DECIMAL(10,4)',
    'macd_hist': 'DECIMAL(10,4)',
}

UPSERT_SQL = f"""
INSERT INTO {TARGET_TABLE} (trade_date, stock_id, rsi14, k9, d9, macd_dif, macd_dea, macd_hist)
SELECT trade_date, stock_id, rsi14, k9, d9, macd_dif, macd_dea, macd_hist FROM {TMP_TABLE} t
ON DUPLICATE KEY UPDATE
    rsi14     = t.rsi14,
    k9        = t.k9,
    d9        = t.d9,
    macd_dif  = t.macd_dif,
    macd_dea  = t.macd_dea,
    macd_hist = t.macd_hist
"""


# =============================================================================
# 計算（純函式，不碰 DB，方便測試）
# =============================================================================
def calc_one_stock(g: pd.DataFrame) -> pd.DataFrame:
    """單一股票的指標計算；g 需含 trade_date, close_price, high_price, low_price"""
    g = g.sort_values('trade_date').copy()
    c = g['close_price']
    n = np.arange(1, len(g) + 1)          # 第幾筆資料（1-based），用來判斷資料是否足夠

    # ── RSI(14)：Wilder 平滑 = alpha 1/14 的遞迴 EMA
    diff = c.diff()
    gain = diff.clip(lower=0).ewm(alpha=1 / 14, adjust=False).mean()
    loss = (-diff.clip(upper=0)).ewm(alpha=1 / 14, adjust=False).mean()
    rsi = 100 - 100 / (1 + gain / loss)
    rsi = rsi.where(loss != 0, np.where(gain > 0, 100.0, 50.0))   # 期間內沒有下跌 → 100；完全沒動 → 50
    g['rsi14'] = rsi.where(n >= MIN_ROWS['rsi14'])

    # ── KD(9,3,3)：台灣常用算法
    #    RSV = (今收 - 9日最低) / (9日最高 - 9日最低) × 100
    #    K = 2/3 × 前K + 1/3 × RSV；D = 2/3 × 前D + 1/3 × K；K、D 初始值 50
    low9 = g['low_price'].rolling(9, min_periods=1).min()
    high9 = g['high_price'].rolling(9, min_periods=1).max()
    rsv = ((c - low9) / (high9 - low9) * 100).replace([np.inf, -np.inf], np.nan).fillna(50)
    k = _ema_with_seed(rsv, alpha=1 / 3, seed=50.0)
    d = _ema_with_seed(k, alpha=1 / 3, seed=50.0)
    enough_kd = n >= MIN_ROWS['kd']
    g['k9'] = k.where(enough_kd)
    g['d9'] = d.where(enough_kd)

    # ── MACD(12,26,9)
    #    DIF = EMA12 - EMA26；DEA(訊號線) = DIF 的 EMA9；柱狀體 = DIF - DEA
    dif = c.ewm(span=12, adjust=False).mean() - c.ewm(span=26, adjust=False).mean()
    dea = dif.ewm(span=9, adjust=False).mean()
    enough_macd = n >= MIN_ROWS['macd']
    g['macd_dif'] = dif.where(enough_macd)
    g['macd_dea'] = dea.where(enough_macd)
    g['macd_hist'] = (dif - dea).where(enough_macd)
    return g


def _ema_with_seed(s: pd.Series, alpha: float, seed: float) -> pd.Series:
    """遞迴 EMA，指定初始值（KD 慣例以 50 起算）：y0 = (1-α)·seed + α·x0"""
    prepended = pd.concat([pd.Series([seed]), s.reset_index(drop=True)], ignore_index=True)
    out = prepended.ewm(alpha=alpha, adjust=False).mean().iloc[1:]
    out.index = s.index
    return out


def calc_indicators(df: pd.DataFrame) -> pd.DataFrame:
    """全市場計算：逐檔計算再合併。
    不用 groupby().apply()：pandas 3.x 的 apply 不再保留分組欄位 stock_id。"""
    if df.empty:
        return df.assign(**{c: pd.Series(dtype=float) for c in INDICATOR_COLS})
    return pd.concat([calc_one_stock(g) for _, g in df.groupby('stock_id', sort=False)],
                     ignore_index=True)


def round_for_db(out: pd.DataFrame) -> pd.DataFrame:
    out = out.copy()
    out[['rsi14', 'k9', 'd9']] = out[['rsi14', 'k9', 'd9']].round(2)
    out[['macd_dif', 'macd_dea', 'macd_hist']] = out[['macd_dif', 'macd_dea', 'macd_hist']].round(4)
    return out


# =============================================================================
# DB
# =============================================================================
def load_quotes(engine, from_date: pd.Timestamp, to_date: pd.Timestamp) -> pd.DataFrame:
    start = from_date - pd.Timedelta(days=WARMUP_DAYS)
    df = pd.read_sql(
        text("""
            SELECT trade_date, stock_id, close_price, high_price, low_price
            FROM stock_daily_quotes
            WHERE trade_date BETWEEN :start AND :end
              AND close_price IS NOT NULL
              AND high_price  IS NOT NULL
              AND low_price   IS NOT NULL
        """),
        engine,
        params={'start': start.date(), 'end': to_date.date()},
    )
    if df.empty:
        return df
    df['trade_date'] = pd.to_datetime(df['trade_date'])
    price_cols = ['close_price', 'high_price', 'low_price']
    df[price_cols] = df[price_cols].astype(float)
    return df


def ensure_table(conn):
    """建表（不存在時）＋補上缺少的指標欄位（表已存在但是舊版時）"""
    conn.execute(text(CREATE_TABLE_SQL))
    existing = {r[0] for r in conn.execute(text(
        "SELECT COLUMN_NAME FROM INFORMATION_SCHEMA.COLUMNS "
        "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = :t"), {'t': TARGET_TABLE})}
    missing = [c for c in INDICATOR_COLS if c not in existing]
    if missing:
        adds = ', '.join(f'ADD COLUMN {c} {INDICATOR_COL_DDL[c]}' for c in missing)
        conn.execute(text(f'ALTER TABLE {TARGET_TABLE} {adds}'))
        print(f'[Indicator] 已補上欄位: {", ".join(missing)}')


def save_indicators(engine, out: pd.DataFrame) -> int:
    rows = out[['trade_date', 'stock_id'] + INDICATOR_COLS].copy()
    rows['trade_date'] = rows['trade_date'].dt.date
    with engine.begin() as conn:
        ensure_table(conn)
        rows.to_sql(TMP_TABLE, conn, if_exists='replace', index=False, chunksize=5000)
        affected = conn.execute(text(UPSERT_SQL)).rowcount
        conn.execute(text(f'DROP TABLE IF EXISTS {TMP_TABLE}'))
    return affected


def run(from_str: str, to_str: str, dry_run: bool = False) -> dict:
    from_date, to_date = _parse_date(from_str), _parse_date(to_str)
    if from_date > to_date:
        raise ValueError(f'起始日 {from_str} 晚於結束日 {to_str}')

    engine = create_engine(config.sqlalchemy_url(), pool_pre_ping=True)
    try:
        df = load_quotes(engine, from_date, to_date)
        if df.empty:
            return _result('skip', f'{from_str}~{to_str} 無行情資料，跳過', 0, 0)

        out = calc_indicators(df)
        out = out[(out['trade_date'] >= from_date) & (out['trade_date'] <= to_date)]
        if out.empty:
            return _result('skip', f'{from_str}~{to_str} 為休市日或尚未爬取資料，跳過', 0, 0)

        out = round_for_db(out)
        if dry_run:
            sample = out[out['stock_id'] == '2330'].tail(3)
            return _result('success', f'{from_str}~{to_str} 試算完成（dry-run，未寫入 DB）', len(out), 0,
                           stocks=int(out['stock_id'].nunique()),
                           null_counts={c: int(out[c].isna().sum()) for c in INDICATOR_COLS},
                           sample_2330=sample[['trade_date', 'close_price'] + INDICATOR_COLS]
                           .assign(trade_date=sample['trade_date'].dt.strftime('%Y-%m-%d'))
                           .to_dict(orient='records'))
        affected = save_indicators(engine, out)
        return _result('success', f'{from_str}~{to_str} RSI/KD/MACD 計算完成',
                       len(out), affected, stocks=int(out['stock_id'].nunique()))
    finally:
        engine.dispose()


# =============================================================================
# 自我測試（不連 DB）
# =============================================================================
def self_test() -> dict:
    rng = np.random.default_rng(0)
    frames = []
    for sid, days in [('2330', 300), ('1101', 300), ('9999', 20)]:   # 9999 模擬新上市
        close = 100 + rng.normal(0, 1, days).cumsum()
        frames.append(pd.DataFrame({
            'trade_date': pd.bdate_range('2025-10-01', periods=days),
            'stock_id': sid,
            'close_price': close,
            'high_price': close + rng.uniform(0, 2, days),
            'low_price': close - rng.uniform(0, 2, days),
        }))
    # 一字盤（最高 = 最低）：檢查 KD 分母為 0 的處理
    flat = pd.DataFrame({'trade_date': pd.bdate_range('2025-10-01', periods=60), 'stock_id': '8888',
                         'close_price': 50.0, 'high_price': 50.0, 'low_price': 50.0})
    frames.append(flat)

    out = round_for_db(calc_indicators(pd.concat(frames, ignore_index=True)))
    last = out.sort_values('trade_date').groupby('stock_id').tail(1).set_index('stock_id')

    checks = {
        'stock_id 欄位保留': 'stock_id' in out.columns,
        '筆數不變': len(out) == sum(len(f) for f in frames),
        'RSI 介於 0~100': bool(out['rsi14'].dropna().between(0, 100).all()),
        'K、D 介於 0~100': bool(out[['k9', 'd9']].dropna().stack().between(0, 100).all()),
        '柱狀體 = DIF - DEA': bool(((out['macd_dif'] - out['macd_dea'] - out['macd_hist']).abs().dropna() < 1e-3).all()),
        '新上市(20天) MACD 為空': bool(pd.isna(last.loc['9999', 'macd_hist'])),
        '新上市(20天) RSI 有值': bool(pd.notna(last.loc['9999', 'rsi14'])),
        '一字盤 KD = 50': bool(last.loc['8888', 'k9'] == 50 and last.loc['8888', 'd9'] == 50),
        '一字盤 RSI = 50': bool(last.loc['8888', 'rsi14'] == 50),
    }
    ok = all(checks.values())
    return {
        'status': 'success' if ok else 'error',
        'message': '自我測試通過' if ok else '自我測試失敗',
        'checks': checks,
        'sample': last.loc['2330', ['close_price'] + INDICATOR_COLS].round(2).to_dict(),
    }


# =============================================================================
# 工具
# =============================================================================
def _parse_date(s: str) -> pd.Timestamp:
    if not re.fullmatch(r'\d{8}|\d{4}-\d{2}-\d{2}', s):
        raise ValueError(f'日期格式錯誤：{s}（請用 YYYYMMDD 或 YYYY-MM-DD）')
    for fmt in ('%Y%m%d', '%Y-%m-%d'):
        try:
            return pd.Timestamp(datetime.strptime(s, fmt))
        except ValueError:
            pass
    raise ValueError(f'日期格式錯誤：{s}（請用 YYYYMMDD 或 YYYY-MM-DD）')


def _result(status: str, message: str, rows: int, affected: int, **extra) -> dict:
    return {'status': status, 'message': message, 'rows': rows, 'affected': affected, **extra}


if __name__ == '__main__':
    args = sys.argv[1:]
    dry_run = '--dry-run' in args
    args = [a for a in args if a != '--dry-run']
    try:
        if args == ['--self-test']:
            result = self_test()
        elif len(args) == 1:
            result = run(args[0], args[0], dry_run)
        elif len(args) == 2:
            result = run(args[0], args[1], dry_run)
        else:
            print(__doc__)
            result = {'status': 'error', 'message': '參數錯誤'}
    except Exception as e:
        result = {'status': 'error', 'message': f'{type(e).__name__}: {e}'}

    # 最終輸出（Java 讀取的最後一行）
    print(json.dumps(result, ensure_ascii=False, default=str))
    sys.exit(0 if result.get('status') in ('success', 'skip') else 1)
