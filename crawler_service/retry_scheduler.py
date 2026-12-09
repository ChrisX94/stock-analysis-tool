from confluent_kafka import Producer
from error_log_manager import ErrorLogManager
import config

# 設定統一由 config.py 從環境變數讀取 (Java 呼叫時會透過環境變數傳入)
db_err_manager = ErrorLogManager(config.DB_HOST, config.DB_USER, config.DB_PASSWORD, config.DB_NAME, config.DB_PORT)
producer = Producer({'bootstrap.servers': config.KAFKA_BOOTSTRAP_SERVERS})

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