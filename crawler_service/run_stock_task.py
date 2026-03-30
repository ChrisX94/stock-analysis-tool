import sys
import json
import time
import traceback
from sqlalchemy.exc import OperationalError  # 導入 SQL 錯誤類別
from data_arrange import DataArrangement as da
from get_data_from_twse import GetStockDataFromTWSE
from get_data_from_twse.SaveDataToDB import SaveDataToDB

def main_logic(date_str, db_user, db_pw, db_host, db_name):
    """
    核心爬蟲邏輯：加入資料庫重試機制
    """
    result = {
        "status": "pending",
        "date": date_str,
        "message": "",
        "count": 0
    }

    try:
        # 1. 抓取資料 (這部分通常不影響 DB)
        df = GetStockDataFromTWSE.fetch_twse_data(date_str)
        
        if df is not None and not df.empty:
            # 2. 資料整理
            df = da.data_arrange_on_decr_incr(df)
            df = da.convert_data_type(df)
            
            # 3. 存入資料庫 (加入重試邏輯)
            max_retries = 5
            for i in range(max_retries):
                try:
                    SaveDataToDB.save_to_db(df, date_str, db_user, db_pw, db_host, db_name)
                    # 成功寫入就跳出循環
                    break 
                except OperationalError as e:
                    # 如果是連線被拒絕 (111) 或 找不到 Host
                    if i < max_retries - 1:
                        wait_time = 5
                        print(f"⚠️ [DB 連線失敗] 嘗試中 ({i+1}/{max_retries})，{wait_time}秒後重試...")
                        time.sleep(wait_time)
                        continue
                    else:
                        # 超過重試次數，丟出例外讓外層 except 捕捉
                        raise e
            
            result["status"] = "success"
            result["message"] = f"Successfully processed {date_str}"
            result["count"] = len(df)
            return True, result
            
        else:
            # 平日公定假日
            result["status"] = "failed"
            result["message"] = f"No data for {date_str} (Holiday)"
            return True, result

    except Exception as e:
        # 只有真正無法復原的錯誤才回傳 False
        result["status"] = "error"
        result["message"] = str(e)
        traceback.print_exc()
        return False, result

if __name__ == "__main__":
    if len(sys.argv) < 6:
        print(json.dumps({"status": "error", "message": "Missing args"}))
        sys.exit(1)
    
    success, res = main_logic(sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4], sys.argv[5])
    print(json.dumps(res))
    sys.exit(0 if success else 1)