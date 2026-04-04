# 📈 TWStock 分散式股票爬蟲系統 (TWStock Automation)

這是一個結合 **Java Spring Boot**、**Apache Kafka** 與 **Python** 的非同步股票數據抓取系統。採用「生產者-消費者」架構，確保數據抓取的高可用性與系統穩定性。

---

## 🏗️ 系統架構 (System Architecture)
- **Java API (Producer)**: 負責接收用戶請求、日期邏輯處理、定時任務派發（Port: 8087）。
- **Apache Kafka (Message Broker)**: 作為任務緩衝池，確保任務持久化且具備削峰填谷能力（Port: 9092）。
- **Python Worker (Consumer)**: 負責執行證交所爬蟲、數據清洗與寫入資料庫，具備手動提交 (Manual Commit) 機制。
- **MySQL**: 儲存台股歷史行情（支援本地 3306 與 Docker 3307 映射）
---

## 🚀 快速啟動指南 (Quick Start)

### 1. 啟動基礎設施 (Docker)
確保 Docker Desktop 已啟動，在專案根目錄執行：

docker compose up -d

docker compose up -d --build     

注意： 此指令會啟動 Zookeeper、Kafka (9092) 以及 MySQL (3307)。啟動後請使用 docker ps 確認狀態。


Check Kafka log :docker logs -f stock_worker


Clear persistent data: docker volume rm twstock_kafka_data
### 2. 初始化 Kafka Topic (僅需執行一次)
手動建立任務通訊管道：

Bash
docker exec -it stock_kafka kafka-topics --create --topic stock-fetch-tasks --bootstrap-server localhost:9092 --partitions 1 --replication-factor 1
### 3. 啟動 Java 後端 (Spring Boot)
使用 IntelliJ 或終端機啟動 TwStockApplication：

關鍵配置：連線至本機 MySQL (3306) 與 Docker Kafka (9092)。

強健性設計：配置 MAX_BLOCK_MS_CONFIG 為 5000ms，若 Kafka 未啟動將直接報錯，防止請求卡死。

### 4. 啟動 Python 爬蟲 (Worker)
切換至爬蟲目錄，安裝環境並啟動：

Bash
# 安裝依賴 (初次使用)
pip install confluent-kafka pandas sqlalchemy pymysql

# 啟動監聽程式
python kafka_worker.py
📬 API 使用範例
1. 單日抓取任務
Method: POST

URL: http://localhost:8087/api/crawler/update

Body: { "date": "20260328" }

2. 批量抓取 (自動過濾週末)
Method: POST

URL: http://localhost:8087/api/crawler/batch-update

Body:

JSON
{ 
  "startDate": "20260301", 
  "endDate": "20260328" 
}
🛠️ 開發與維護指令
查看 Python 抓取進度 (Log)：

Bash
# 若 Worker 已容器化
docker logs -f stock_worker 
檢查 Kafka 任務堆積量 (Lag Check)：

Bash
docker exec -it stock_kafka kafka-consumer-groups --bootstrap-server localhost:9092 --group stock-crawler-group --describe
資料庫管理：

本機連線：localhost:3306 (root/Hammer49)

Docker 連線：localhost:3307 (root/Hammer49)

📝 待辦事項 (Todo List)
[ ] 錯誤重試機制 (Retry Bucket):

[ ] 針對證交所網站維修或 API 限流建立自動重新排隊邏輯。

[ ] 增加指數補償等待時間 (Exponential Backoff)。

[ ] Telegram 機器人通知:

[ ] 任務成功完成後發送當日統計摘要。

[ ] 系統異常時發送即時報警通知。

[ ] 數據視覺化:

[ ] 開發前端頁面展示抓取到的歷史數據。

[ ] 整合 K 線圖 (Chart.js / ECharts)。

💡 核心設計備註
一致性: Python Worker 禁用 auto.commit，確保資料確實寫入 MySQL 後才更新 Kafka Offset。

解耦: Java 端不直接呼叫 Python，透過 Kafka 緩衝，即使爬蟲服務暫時關閉，任務也不會遺失。