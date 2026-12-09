import pandas as pd
from sqlalchemy import create_engine, text
from sqlalchemy.exc import SQLAlchemyError
import config

def sync_stock_master(df, dbUser, dbPassword, dbHost, db_name, db_port=None):
    # --- 1. 資料清理 ---
    try:
        df_to_db = df.rename(columns={'industry_category': 'category', 'type': 'market_type'})
        df_to_db['date'] = pd.to_datetime(df_to_db['date'], errors='coerce')
        # 去重，保留最新日期
        df_final = df_to_db.sort_values('date').drop_duplicates(subset=['stock_id'], keep='last')
    except Exception as e:
        return f"❌ 資料預處理發生錯誤: {str(e)}"

    # --- 2. 連線資訊 (未指定 port 時使用環境變數 DB_PORT) ---
    engine = create_engine(
        config.sqlalchemy_url(dbHost, db_port, dbUser, dbPassword, db_name),
        pool_pre_ping=True
    )

    # --- 3. 執行同步邏輯 ---
    try:
        # 使用 engine.begin() 會自動 commit，若出錯則自動 rollback
        with engine.begin() as conn:
            # A. 寫入暫存表
            df_final.to_sql('stock_tmp', con=conn, if_exists='replace', index=False)

            # B. 執行 Upsert (使用 MySQL 特有的 ON DUPLICATE KEY UPDATE)
            upsert_sql = """
            INSERT INTO stock_master (stock_id, stock_name, category, market_type, date)
            SELECT stock_id, stock_name, category, market_type, date FROM stock_tmp
            ON DUPLICATE KEY UPDATE 
                stock_name  = IF(VALUES(date) > stock_master.date, VALUES(stock_name), stock_master.stock_name),
                category    = IF(VALUES(date) > stock_master.date, VALUES(category), stock_master.category),
                market_type = IF(VALUES(date) > stock_master.date, VALUES(market_type), stock_master.market_type),
                date        = IF(VALUES(date) > stock_master.date, VALUES(date), stock_master.date);
            """
            conn.execute(text(upsert_sql))
            
            # C. 刪除暫存表
            conn.execute(text("DROP TABLE IF EXISTS stock_tmp"))
            
        result_msg = f"✅ 成功處理 {len(df_final)} 筆資料同步。"
        return result_msg

    except SQLAlchemyError as se:
        error_msg = f"❌ 資料庫操作失敗: {str(se)}"
        print(error_msg)
        return error_msg
    
    except Exception as e:
        error_msg = f"❌ 發生未知錯誤: {str(e)}"
        print(error_msg)
        return error_msg

    finally:
        # --- 4. 資源釋放 ---
        try:
            # 再次確認暫存表已刪除
            with engine.connect() as conn:
                conn.execute(text("DROP TABLE IF EXISTS stock_tmp"))
                conn.commit()
        except:
            pass 
        
        # 強制銷毀連線池
        engine.dispose()