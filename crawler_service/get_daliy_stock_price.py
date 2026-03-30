from data_arrange import DataArrangement as da
from get_data_from_twse import GetStockDataFromTWSE
from get_data_from_twse import SaveDataToDB
from get_data_from_find_mind import Save_Stock_Master_data_To_DB
from FinMind.data import DataLoader
import pandas as pd

def sync_stock_info(api_token, db_config):
    """更新台股總覽清單 (FinMind)"""
    api = DataLoader()
    api.login_by_token(api_token=api_token)
    
    try:
        data = api.taiwan_stock_info()
        if data.empty:
            print("Warning: Received empty data from FinMind.")
            return False
        
        # 篩選上市股票
        data = data[data['type'] == 'twse']
        
        status = Save_Stock_Master_data_To_DB.sync_stock_master(
            data, 
            db_config['user'], 
            db_config['password'], 
            db_config['host'], 
            db_config['db_name']
        )
        print(f"Master Data Sync Status: {status}")
        return True
    except Exception as e:
        print(f"Failed to sync master data: {e}")
        return False

def fetch_and_save_daily_data(date_str, db_config):
    """抓取特定日期的交易資料並存入資料庫 (TWSE)"""
    print(f"正在處理日期: {date_str}...")
    
    df = GetStockDataFromTWSE.fetch_twse_data(date_str)
    
    if df is not None and not df.empty:
        # 資料整理與轉型
        df = da.data_arrange_on_decr_incr(df)
        df = da.convert_data_type(df)
        
        # 存入資料庫
        SaveDataToDB.save_to_db(
            df, 
            date_str, 
            db_config['user'], 
            db_config['password'], 
            db_config['host'], 
            db_config['db_name']
        )
        print(f"{date_str} 資料抓取並寫入成功！")
        return True
    else:
        print(f"{date_str} 無資料（可能是假日或 API 限制）")
        return False

# ==========================================
# 執行範例
# ==========================================
if __name__ == "__main__":
    # 1. 設定參數
    MY_DB_CONFIG = {
        'user': 'root',
        'password': 'Hammer49',
        'host': 'localhost',
        'db_name': 'stock_db'
    }
    MY_TOKEN = "eyJ0eXAiOiJKV1QiLCJhbGciOiJIUzI1NiJ9..." # 建議放在環境變數
    TARGET_DATE = '20260304'

    # 2. 執行更新基本資訊
    sync_stock_info(MY_TOKEN, MY_DB_CONFIG)

    # 3. 執行抓取每日成交資料
    fetch_and_save_daily_data(TARGET_DATE, MY_DB_CONFIG)