import pymysql
import traceback
import socket

class ErrorLogManager:
    def __init__(self, host, user, password, db, port=3306):
        self.config = {
            'host': host,
            'port': int(port),
            'user': user,
            'password': password,
            'database': db,
            'charset': 'utf8mb4',
            'cursorclass': pymysql.cursors.DictCursor
        }
        self.worker_host = socket.gethostname()

    def _get_connection(self):
        return pymysql.connect(**self.config)

    def record_error(self, task_date, task_type, error_msg, stack_trace=None, stock_code=None):
        """新增或更新錯誤紀錄"""
        conn = self._get_connection()
        try:
            with conn.cursor() as cursor:
                # 使用 ON DUPLICATE KEY UPDATE 確保同一天同類型的錯誤不會重複產生多條 Record
                # 需先確認是否有 unique index (task_date, task_type, stock_code)
                sql = """
                INSERT INTO error_logs 
                (task_date, task_type, stock_code, error_message, stack_trace, worker_host, status, retry_count)
                VALUES (%s, %s, %s, %s, %s, %s, 'failed', 0)
                ON DUPLICATE KEY UPDATE
                error_message = VALUES(error_message),
                stack_trace = VALUES(stack_trace),
                worker_host = VALUES(worker_host),
                status = 'failed',
                updated_at = CURRENT_TIMESTAMP
                """
                cursor.execute(sql, (task_date, task_type, stock_code, str(error_msg)[:255], stack_trace, self.worker_host))
            conn.commit()
        except Exception as e:
            print(f"DB Error (record_error): {e}")
        finally:
            conn.close()

    def get_failed_tasks(self, task_type="price_fetch"):
        """讀取所有狀態為 failed 的任務"""
        conn = self._get_connection()
        try:
            with conn.cursor() as cursor:
                sql = "SELECT * FROM stock_db.error_logs WHERE status = 'failed' AND task_type = %s"
                cursor.execute(sql, (task_type,))
                return cursor.fetchall()
        finally:
            conn.close()

    def mark_as_retrying(self, task_date, task_type):
        """更新狀態為重試中並增加重試計數"""
        conn = self._get_connection()
        try:
            with conn.cursor() as cursor:
                sql = """
                UPDATE error_logs 
                SET status = 'retrying', retry_count = retry_count + 1 
                WHERE task_date = %s AND task_type = %s
                """
                cursor.execute(sql, (task_date, task_type))
            conn.commit()
        finally:
            conn.close()

    def mark_as_resolved(self, task_date, task_type):
        """修復成功後更新狀態"""
        conn = self._get_connection()
        try:
            with conn.cursor() as cursor:
                sql = "UPDATE error_logs SET status = 'resolved' WHERE task_date = %s AND task_type = %s"
                cursor.execute(sql, (task_date, task_type))
            conn.commit()
        finally:
            conn.close()