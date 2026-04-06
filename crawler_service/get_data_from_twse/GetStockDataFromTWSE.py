import subprocess
import json
import pandas as pd
import logging
import sys

# 配置 Logging：確保在 Jupyter Lab 和 Log 檔都能看到
logging.basicConfig(
    level=logging.INFO,
    format='%(asctime)s [%(levelname)s] %(message)s',
    handlers=[
        logging.StreamHandler(sys.stdout),
        logging.FileHandler("twse_crawler.log", encoding="utf-8")
    ]
)
logger = logging.getLogger(__name__)

def fetch_twse_data(date_str):
    url = f"https://www.twse.com.tw/exchangeReport/MI_INDEX?response=json&date={date_str}&type=ALLBUT0999"
    
    cmd = [
        'curl', '-k', '-L', '-s',
        '-H', 'Referer: https://www.twse.com.tw/zh/page/trading/exchange/MI_INDEX.html',
        '-H', 'Accept: application/json, text/javascript, */*; q=0.01',
        '-H', 'X-Requested-With: XMLHttpRequest',
        '-A', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36',
        url
    ]
    
    logger.info(f"===> 執行抓取任務: {date_str}")
    
    try:
        # 移除 check=True，改用手動判斷 returncode 避免 Exception 直接中斷
        result = subprocess.run(cmd, capture_output=True, text=True, timeout=30)
        
        if result.returncode != 0:
            logger.error(f"Curl 執行失敗 (代碼 {result.returncode}): {result.stderr}")
            raise ConnectionError(f"CURL_FAILED_{result.returncode}")

        if not result.stdout.strip():
            logger.warning(f"{date_str}: 伺服器回傳空內容 (可能是連假或 IP 被擋)")
            return None

        # 解析 JSON
        try:
            data = json.loads(result.stdout)
        except json.JSONDecodeError:
            logger.error(f"JSON 解析失敗，內容可能非 JSON 格式。開頭: {result.stdout[:100]}")
            return None
        
        # 判斷證交所狀態
        stat = data.get('stat', '')
        if '很抱歉，沒有符合條件的資料!' in stat :
            logger.info(f" {date_str} 證交所判定為無交易資料 (休市)。")
            return "MARKET_CLOSED"
        elif "查詢日期大於今日，請重新查詢!" in stat:
            logger.warning(f"🚫 {date_str} 日期超過今天。")
            return "INVALID_DATE"
        elif stat != 'OK':
            logger.warning(f"{date_str} 證交所回傳非 OK 狀態: {stat}")
            return None

        # 模糊比對表格標題
        # 關鍵字：包含「每日收盤行情」且包含「全部」，但不包含「委託買賣」
        target_keyword = "每日收盤行情"
        sub_keyword = "全部"
        
        for table in data.get('tables', []):
            title = table.get('title', '')
            if target_keyword in title and sub_keyword in title:
                logger.info(f"找到目標表格: {title}")
                
                fields = table.get('fields', [])
                rows = table.get('data', [])
                
                df = pd.DataFrame(rows)
                
                # 欄位對齊檢查
                if len(df.columns) == len(fields):
                    df.columns = fields
                    logger.info(f"{date_str} 成功轉換 DataFrame，共 {len(df)} 筆資料")
                    return df
                else:
                    logger.error(f"欄位數量不匹配! 標題: {len(fields)} 欄, 資料: {len(df.columns)} 欄")
                    return None
            
        logger.error(f"{date_str}: 在 tables 中找不到包含 '{target_keyword}' 的表格")
        
    except (ConnectionError, subprocess.TimeoutExpired) as e:
        # 💡 重要：將連線類錯誤往上拋，讓 Worker 的 error_manager 抓到
        raise e
    except Exception as e:
        logger.error(f"發生未預期錯誤: {str(e)}", exc_info=True)
        # 💡 重要：其它錯誤也拋出，確保不被當作成功處理
        raise e
    
    return None