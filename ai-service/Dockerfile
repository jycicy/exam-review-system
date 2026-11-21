FROM python:3.12-slim
WORKDIR /app
COPY requirements.lock .
RUN pip install --no-cache-dir -r requirements.lock \
    && python -c "from chromadb.utils.embedding_functions import ONNXMiniLM_L6_V2; ONNXMiniLM_L6_V2()"
COPY app ./app
EXPOSE 43122
CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "43122"]
