from confluent_kafka import Producer
from error_log_manager import ErrorLogManager
import json
import sys

DB_HOST = sys.argv[1]
DB_USER = sys.argv[2]
DB_PW   = sys.argv[3]
DB_NAME = sys.argv[4]
# BOOTSTRAP_SERVERS = sys.argv[5]
BOOTSTRAP_SERVERS = '127.0.0.1:9092'
db_err_manager = ErrorLogManager(DB_HOST, DB_USER, DB_PW, DB_NAME)
producer = Producer({'bootstrap.servers': BOOTSTRAP_SERVERS})

def retry_failed_tasks():
    failed_tasks = db_err_manager.get_failed_tasks("price_fetch")
    
    if not failed_tasks:
        print("🙌 沒有需要重試的錯誤任務。")
        return

    print(f"🔄 發現 {len(failed_tasks)} 個失敗任務，準備重新發送至 Kafka...")
    
    for task in failed_tasks:
        task_date = str(task['task_date'])
        
        # 1. 更新資料庫狀態為重試中
        db_err_manager.mark_as_retrying(task_date, "price_fetch")
        
        # 2. 重新發送到 Kafka Topic
        producer.produce('stock-fetch-tasks', value=task_date.encode('utf-8'))
        
    producer.flush()
    print("🚀 所有失敗任務已重新進入隊列。")

if __name__ == "__main__":
    retry_failed_tasks()