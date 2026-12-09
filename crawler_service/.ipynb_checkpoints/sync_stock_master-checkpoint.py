import sys
import json
import pandas as pd
import logging
from FinMind.data import DataLoader
from sqlalchemy import create_engine, text

# 強制關閉 FinMind 或其他套件的 INFO Log
logging.getLogger().setLevel(logging.ERROR)

def sync_stock_master(token, u, p, h, d):
    engine = None
    try:
        api = DataLoader()
        if token and token.strip():
            api.login_by_token(token)
            
        df = api.taiwan_stock_info()
        
        if df is None or not isinstance(df, pd.DataFrame) or df.empty:
            return False, "FinMind 回傳資料為空"

        # 資料清理
        df_to_db = df.rename(columns={'industry_category': 'category', 'type': 'market_type'})
        df_to_db['date'] = pd.to_datetime(df_to_db['date'], errors='coerce')
        df_final = df_to_db.sort_values('date').drop_duplicates(subset=['stock_id'], keep='last').dropna(subset=['date'])

        # 寫入 (注意 Port 3307)
        engine = create_engine(f'mysql+pymysql://{u}:{p}@{h}:3307/{d}?charset=utf8mb4')
        with engine.begin() as conn:
            df_final.to_sql('stock_tmp', conn, if_exists='replace', index=False)
            upsert_sql = """
            INSERT INTO stock_master (stock_id, stock_name, category, market_type, date)
            SELECT stock_id, stock_name, category, market_type, date FROM stock_tmp
            ON DUPLICATE KEY UPDATE 
                stock_name  = IF(VALUES(date) >= stock_master.date, VALUES(stock_name), stock_master.stock_name),
                category    = IF(VALUES(date) >= stock_master.date, VALUES(category), stock_master.category),
                market_type = IF(VALUES(date) >= stock_master.date, VALUES(market_type), stock_master.market_type),
                date        = IF(VALUES(date) >= stock_master.date, VALUES(date), stock_master.date);
            """
            conn.execute(text(upsert_sql))
            conn.execute(text("DROP TABLE IF EXISTS stock_tmp"))
            
        return True, f"✅ 成功同步 {len(df_final)} 筆主檔資料"
        
    except Exception as e:
        return False, str(e)
    finally:
        if engine:
            engine.dispose()

if __name__ == "__main__":
    # 按照你的 Java command 順序接收:
    # args[1]: token, args[2]: user, args[3]: pw, args[4]: host, args[5]: db
    if len(sys.argv) < 6:
        print(json.dumps({"status": "error", "message": "Python 參數不足"}, ensure_ascii=False))
        sys.exit(1)
        
    success, msg = sync_stock_master(sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4], sys.argv[5])
    
    # 最終輸出 (這會是 Java 抓到的 lastLine)
    print(json.dumps({"status": "success" if success else "error", "message": msg}, ensure_ascii=False))