import sys
import json
import time
import logging
import traceback
from sqlalchemy.exc import OperationalError
from data_arrange import DataArrangement as da
from get_data_from_twse import GetStockDataFromTWSE
from get_data_from_twse.SaveDataToDB import SaveDataToDB
import config

# 取得與 worker.py 同一個 logger 名稱，這樣設定會同步
logger = logging.getLogger("StockWorker")

def main_logic(date_str):
    """
    核心爬蟲邏輯：包含資料抓取、整理、與資料庫重試機制
    """
    result = {
        "status": "pending",
        "date": date_str,
        "message": "",
        "count": 0
    }

    try:
        # 1. 抓取資料
        logger.info(f"🌐 [Step 1] 正在從 TWSE 抓取資料: {date_str}...")
        df = GetStockDataFromTWSE.fetch_twse_data(date_str)
        
        # 💡 修正點：處理字串回傳 (休市或無效日期)
        if isinstance(df, str):
            if df == "MARKET_CLOSED":
                logger.info(f"🏖️ {date_str} 確認為休市日，跳過任務。")
                result["status"] = "success"
                result["message"] = "MARKET_CLOSED"
                return True, result
            elif df == "INVALID_DATE":
                logger.warning(f"🚫 {date_str} 為無效日期（超過今日）。")
                result["status"] = "failed"
                result["message"] = "INVALID_DATE"
                return True, result
            else:
                # 其它未預期的字串回傳
                result["status"] = "failed"
                result["message"] = f"Unknown status: {df}"
                return False, result

        # 2. 處理正常的 DataFrame 資料
        if df is not None and not df.empty:
            logger.info(f"🧹 [Step 2] 資料整理中 (共 {len(df)} 筆)...")
            df = da.data_arrange_on_decr_incr(df)
            df = da.convert_data_type(df)

            # 3. 存入資料庫 (加入重試邏輯)
            max_retries = 5
            for i in range(max_retries):
                try:
                    logger.info(f"💾 [Step 3] 正在寫入資料庫 (嘗試 {i+1}/{max_retries})...")
                    SaveDataToDB.save_to_db(df, date_str, config.DB_USER, config.DB_PASSWORD,
                                            config.DB_HOST, config.DB_NAME, config.DB_PORT)
                    break 
                except OperationalError as e:
                    if i < max_retries - 1:
                        wait_time = 5
                        logger.warning(f"⚠️ [DB 連線失敗] {wait_time}秒後重試...")
                        time.sleep(wait_time)
                        continue
                    else:
                        raise e # 拋出錯誤讓外層紀錄到 error_logs
            
            result["status"] = "success"
            result["message"] = f"Successfully processed {date_str}"
            result["count"] = len(df)
            return True, result
            
        else:
            # 這是預防萬一 fetch_twse_data 回傳了 None 的情況
            logger.info(f"❓ {date_str} 回傳內容為空，無資料處理。")
            result["status"] = "failed"
            result["message"] = f"No data returned for {date_str}"
            return True, result

    except Exception as e:
        result["status"] = "error"
        result["message"] = str(e)
        logger.error(f"🔥 處理日期 {date_str} 時發生異常: {str(e)}", exc_info=True)
        return False, result

if __name__ == "__main__":
    # 若直接執行此檔案 (非透過 Kafka)，仍保留基本 Log 輸出
    logging.basicConfig(level=logging.INFO)
    
    # 只需傳入日期，DB 連線設定由環境變數提供
    if len(sys.argv) < 2:
        print(json.dumps({"status": "error", "message": "Missing args: date"}))
        sys.exit(1)

    success, res = main_logic(sys.argv[1])
    print(json.dumps(res))
    sys.exit(0 if success else 1)