import os
import json
import time
import sys
import logging
import traceback
from confluent_kafka import Consumer, KafkaError
from run_stock_task import main_logic
from error_log_manager import ErrorLogManager 

# ==========================================
# 1. Logging 配置
# ==========================================
logging.basicConfig(
    level=logging.INFO,
    format='%(asctime)s [%(levelname)s] [%(name)s] %(message)s',
    handlers=[
        logging.FileHandler("worker.log", encoding='utf-8'), 
        logging.StreamHandler(sys.stdout)
    ]
)
logger = logging.getLogger("StockWorker")

# ==========================================
# 2. 環境變數與設定
# ==========================================
BOOTSTRAP_SERVERS = os.getenv('KAFKA_BOOTSTRAP_SERVERS', '127.0.0.1:9092')
DB_USER = os.getenv('DB_USER', 'root')
DB_PW = os.getenv('DB_PASSWORD', 'Hammer49')
DB_HOST = os.getenv('DB_HOST', '127.0.0.1') 
DB_NAME = os.getenv('DB_NAME', 'stock_db')

# 初始化錯誤管理工具
error_manager = ErrorLogManager(DB_HOST, DB_USER, DB_PW, DB_NAME)

current_group_id = f'stock-worker-{int(time.time())}'

conf = {
    'bootstrap.servers': BOOTSTRAP_SERVERS,
    'group.id': current_group_id,
    'auto.offset.reset': 'earliest',
    'enable.auto.commit': False,
}

def on_assign_callback(consumer, partitions):
    logger.info(f"🎯 [Kafka Event] 分配成功！分區資訊: {partitions}")

# ==========================================
# 3. 主程式邏輯
# ==========================================
try:
    logger.info(f"🔍 正在初始化 Consumer (Group ID: {current_group_id})...")
    consumer = Consumer(conf)
    consumer.subscribe(['stock-fetch-tasks'], on_assign=on_assign_callback)

    # 測試連線
    try:
        meta = consumer.list_topics(timeout=10)
        logger.info(f"✅ Kafka 連線成功！可用 Topic: {list(meta.topics.keys())}")
    except Exception as e:
        logger.critical(f"❌ 無法連線至 Kafka Broker: {e}")
        sys.exit(1)

    logger.info("🚀 Worker 已啟動，開始監聽任務...")

    while True:
        msg = consumer.poll(1.0)

        if msg is None:
            continue
            
        if msg.error():
            if msg.error().code() == KafkaError._PARTITION_EOF:
                continue
            else:
                logger.error(f"❌ Kafka 消費錯誤: {msg.error()}")
                continue

        # 解析任務
        try:
            date_str = msg.value().decode('utf-8')
        except Exception as e:
            logger.error(f"❌ 訊息解碼失敗: {e} | Raw Data: {msg.value()}")
            continue

        logger.info(f"📥 [新任務] 領到日期: {date_str} (Offset: {msg.offset()})")

        # 執行爬蟲與資料庫寫入
        try:
            start_time = time.time()
            # 呼叫業務邏輯
            success, result = main_logic(date_str, DB_USER, DB_PW, DB_HOST, DB_NAME)
            duration = round(time.time() - start_time, 2)
            
            if success:
                # 情況 A: 成功 (包含正常存檔 或 確認休市)
                consumer.commit(asynchronous=False)
                error_manager.mark_as_resolved(date_str, "price_fetch")
                
                status_msg = result.get('message', 'Done')
                if "MARKET_CLOSED" in status_msg:
                    logger.info(f"🍹 {date_str} 為休市日，標記完成但不存股價。")
                else:
                    logger.info(f"✅ 成功處理: {date_str} | 耗時: {duration}s")
            else:
                # 情況 B: 業務邏輯失敗 (例如: 資料格式錯誤、非預期的 stat)
                reason = result.get('message', '未知業務原因')
                logger.warning(f"⚠️ 處理失敗 (業務中斷): {date_str} | 原因: {reason}")
                
                error_manager.record_error(
                    task_date=date_str, 
                    task_type="price_fetch", 
                    error_msg=reason, 
                    stack_trace="Business Logic Success=False"
                )
                # 業務失敗通常也 commit，避免 Kafka 隊列卡死，改由 error_logs 管理補跑
                consumer.commit(asynchronous=False) 

        except (ConnectionError, TimeoutError) as ce:
            # 情況 C: 網路崩潰 (例如 Curl Code 6)
            error_stack = traceback.format_exc()
            logger.error(f"🌐 網路連線錯誤: {date_str} | {str(ce)}")
            
            error_manager.record_error(
                task_date=date_str, 
                task_type="price_fetch", 
                error_msg=f"Network Error: {str(ce)}", 
                stack_trace=error_stack
            )
            # 💡 網路錯誤不 commit，讓任務留在 Kafka，等連線恢復後重試
            logger.info("💤 網路異常，進入 10 秒冷卻時間...")
            time.sleep(10)

        except Exception as e:
            # 情況 D: 系統崩潰 (Bug、SQL 語法錯誤等)
            error_stack = traceback.format_exc()
            logger.error(f"🔥 系統崩潰: 處理日期 {date_str} 時發生未預期錯誤", exc_info=True)
            
            error_manager.record_error(
                task_date=date_str, 
                task_type="price_fetch", 
                error_msg=f"System Crash: {str(e)}", 
                stack_trace=error_stack
            )
            time.sleep(5)

except KeyboardInterrupt:
    logger.info("🛑 使用者手動停止 Worker")
except Exception as e:
    logger.critical(f"💀 Worker 發生致命錯誤而停止: {e}", exc_info=True)
finally:
    if 'consumer' in locals():
        logger.info("🔌 正在關閉 Kafka Consumer...")
        consumer.close()