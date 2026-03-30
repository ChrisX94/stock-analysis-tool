import os
import json
import time
import sys
from confluent_kafka import Consumer, KafkaError
from run_stock_task import main_logic

# 強制使用 IP 避免解析問題
BOOTSTRAP_SERVERS = os.getenv('KAFKA_BOOTSTRAP_SERVERS', '127.0.0.1:9092')
DB_USER = os.getenv('DB_USER', 'root')
DB_PW = os.getenv('DB_PASSWORD', 'Hammer49')
DB_HOST = os.getenv('DB_HOST', '127.0.0.1') 
DB_NAME = os.getenv('DB_NAME', 'stock_db')

# 每次啟動產生唯一 ID，確保從最早訊息開始讀
current_group_id = f'stock-debug-{int(time.time())}'

conf = {
    'bootstrap.servers': BOOTSTRAP_SERVERS,
    'group.id': current_group_id,
    'auto.offset.reset': 'earliest',
    'enable.auto.commit': False,
    # 增加通訊 Debug (可選: 'broker,topic,consumer')
    # 'debug': 'generic', 
}

def on_assign_callback(consumer, partitions):
    """當 Kafka 成功把任務分配給這台電腦時會觸發"""
    print(f"🎯 [Kafka Event] 分配成功！正在消費分區: {partitions}")

try:
    print(f"🔍 正在初始化 Consumer (Group ID: {current_group_id})...")
    consumer = Consumer(conf)
    
    # 訂閱並加入分配回調
    consumer.subscribe(['stock-fetch-tasks'], on_assign=on_assign_callback)

    # 1. 檢查 Broker 是否真的連得上
    print(f"📡 正在嘗試連線至 Broker: {BOOTSTRAP_SERVERS}...")
    try:
        meta = consumer.list_topics(timeout=10)
        print(f"✅ 連線成功！可用 Topic: {list(meta.topics.keys())}")
    except Exception as e:
        print(f"❌ 無法連線至 Kafka Broker！請確認 Docker 是否啟動。錯誤: {e}")
        sys.exit(1)

    print(f"🚀 Worker 正式啟動，開始輪詢任務...")

    while True:
        # 使用 Polling 狀態提示
        print(f"⏳ 等待訊息中 (Polling)...", end='\r')
        
        msg = consumer.poll(1.0)

        if msg is None:
            continue
            
        if msg.error():
            if msg.error().code() == KafkaError._PARTITION_EOF:
                continue
            else:
                print(f"\n❌ Consumer 發生錯誤: {msg.error()}")
                continue

        # 領到資料
        print("\n" + "="*30)
        date_str = msg.value().decode('utf-8')
        print(f"📥 [新任務] 領到日期: {date_str} (Offset: {msg.offset()})")

        # 執行爬蟲與寫入
        try:
            success, result = main_logic(date_str, DB_USER, DB_PW, DB_HOST, DB_NAME)
            
            if success:
                # 執行成功才提交，保證不丟件
                consumer.commit(asynchronous=False)
                print(f"✅ 處理成功: {result['message']}")
            else:
                print(f"⚠️ 處理失敗 (不提交): {result['message']}，5秒後重試...")
                time.sleep(5)
        except Exception as e:
            print(f"🔥 main_logic 內部崩潰: {e}")
            time.sleep(5)
            
        print("="*30)

except KeyboardInterrupt:
    print("\n🛑 使用者手動停止 Worker")
finally:
    if 'consumer' in locals():
        consumer.close()