import pandas as pd
import logging
from sqlalchemy import create_engine, text

class SaveDataToDB:
    @staticmethod
    def save_to_db(df, trade_date_str, dbUser, dbPassword, dbHost, db_name,db_port=3306):
        """
        df: 你的原始 DataFrame
        trade_date_str: 格式為 '20260226'
        """
        # --- 關鍵修正 1：Port 改為 3307 ---
        # 你的 Docker Compose 將外部 3307 映射到內部的 3306
        connection_string = f'mysql+pymysql://{dbUser}:{dbPassword}@{dbHost}:{db_port}/{db_name}?charset=utf8mb4'
        
        # --- 關鍵修正 2：確保 create_engine 已匯入 ---
        engine = create_engine(connection_string, pool_pre_ping=True)
        
        temp_quotes_table = f"temp_stock_daily_quotes_{trade_date_str}"
        temp_master_table = f"temp_master_check_{trade_date_str}"

        try:
            # 2. 準備資料
            target_df = df.copy()

            # --- 第一步：處理 stock_master (主檔) ---
            master_data = target_df[['證券代號', '證券名稱']].drop_duplicates()
            master_data.columns = ['stock_id', 'stock_name']

            # --- 第二步：準備每日行情資料 ---
            rename_map = {
                '證券代號': 'stock_id',
                '成交股數': 'trade_volume',
                '成交筆數': 'transaction_count',
                '成交金額': 'trade_value',
                '開盤價': 'open_price',
                '最高價': 'high_price',
                '最低價': 'low_price',
                '收盤價': 'close_price',
                '漲跌價差': 'price_change',
                '本益比': 'pe_ratio'
            }
            
            target_df = target_df.rename(columns=rename_map)
            target_df['trade_date'] = trade_date_str
            
            db_columns = [
                'trade_date', 'stock_id', 'trade_volume', 'transaction_count', 
                'trade_value', 'open_price', 'high_price', 'low_price', 
                'close_price', 'price_change', 'pe_ratio'
            ]
            
            quotes_df = target_df[db_columns]

            # 3. 寫入邏輯 (使用 Transaction)
            with engine.begin() as conn:
                # A. 更新 stock_master
                master_data.to_sql(temp_master_table, conn, if_exists='replace', index=False)
                conn.execute(text(f"""
                    INSERT IGNORE INTO stock_master (stock_id, stock_name)
                    SELECT stock_id, stock_name FROM {temp_master_table};
                """))
                conn.execute(text(f"DROP TABLE IF EXISTS {temp_master_table}"))

                # B. 寫入每日行情暫存表
                quotes_df.to_sql(
                    name=temp_quotes_table, 
                    con=conn, 
                    if_exists='replace', 
                    index=False, 
                    chunksize=500
                )
                
                # C. 執行 Upsert
                cols_list = ", ".join(db_columns)
                # 過濾掉 PK (trade_date, stock_id) 不更新，只更新數據欄位
                update_list = ", ".join([f"{c} = VALUES({c})" for c in db_columns if c not in ['trade_date', 'stock_id']])
                
                upsert_sql = text(f"""
                    INSERT INTO stock_daily_quotes ({cols_list})
                    SELECT {cols_list} FROM {temp_quotes_table}
                    ON DUPLICATE KEY UPDATE
                    {update_list};
                """)
                
                conn.execute(upsert_sql)
                
                # D. 清理暫存表
                conn.execute(text(f"DROP TABLE IF EXISTS {temp_quotes_table}"))
                
                print(f"[{trade_date_str}] 資料成功寫入/更新，共 {len(quotes_df)} 筆。")
            
        except Exception as e:
            logging.error(f"寫入資料庫失敗！日期：{trade_date_str}，錯誤訊息：{e}")
            # 發生錯誤時嘗試清理殘留的暫存表
            try:
                with engine.connect() as cleanup_conn:
                    cleanup_conn.execute(text(f"DROP TABLE IF EXISTS {temp_quotes_table}"))
                    cleanup_conn.execute(text(f"DROP TABLE IF EXISTS {temp_master_table}"))
                    cleanup_conn.commit()
            except:
                pass
            raise e
        finally:
            # 徹底釋放連線池
            engine.dispose()