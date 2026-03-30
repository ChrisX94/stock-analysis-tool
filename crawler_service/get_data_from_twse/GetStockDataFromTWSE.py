import subprocess
import json
import pandas as pd

def fetch_twse_data(date_str):
    url = f"https://www.twse.com.tw/exchangeReport/MI_INDEX?response=json&date={date_str}&type=ALLBUT0999"
    
    # 使用系統 curl，加上 -k (不檢查憑證) 與 -L (追蹤重新導向)
    cmd = [
        'curl', '-k', '-L', 
        '-A', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/91.0.4472.124 Safari/537.36',
        url
    ]
    
    try:
        # 執行指令並獲取輸出
        result = subprocess.run(cmd, capture_output=True, text=True, check=True)
        data = json.loads(result.stdout)
        
        if data.get('stat') == 'OK':
            target_title = "每日收盤行情(全部(不含權證、牛熊證))"
            for table in data.get('tables', []):
                if target_title in table.get('title', ''):
                    df = pd.DataFrame(table['data'], columns=table['fields'])
                    return df
        return None
    except Exception as e:
        print(f"系統級抓取依舊失敗: {e}")
        return None