import pandas as pd


def data_arrange_on_decr_incr(df):
    if df is not None:
        df['漲跌(+/-)'] = df['漲跌(+/-)'].str.extract(r'> (.*?) </p>'.replace(' ', ''))
        return df
    else:
        return df

def convert_data_type(df):
    numeric_cols = [
    '成交股數', '成交筆數', '成交金額', '開盤價', '最高價', '最低價', 
    '收盤價', '漲跌價差', '最後揭示買價', '最後揭示買量', 
    '最後揭示賣價', '最後揭示賣量', '本益比']
    for col in numeric_cols:
        # 1. 先把千分位逗號拿掉
        df[col] = df[col].astype(str).str.replace(',', '')
        df[col] = pd.to_numeric(df[col], errors='coerce')
    df.loc[df['漲跌(+/-)'] == '-', '漲跌價差'] *= -1
    return df