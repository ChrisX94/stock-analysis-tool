FROM python:3.13-slim
WORKDIR /app

# 在這裡補上 curl
RUN apt-get update && apt-get install -y \
    gcc \
    g++ \
    libffi-dev \
    curl \
    && rm -rf /var/lib/apt/lists/*

COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

COPY . .
CMD ["sh", "-c", "sleep 15 && python kafka_worker.py"]