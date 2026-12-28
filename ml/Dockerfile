FROM python:3.12-slim
WORKDIR /app
COPY ml/requirements.txt ml/
RUN pip install -q --no-cache-dir --disable-pip-version-check --root-user-action=ignore -r ml/requirements.txt
COPY ml ml
COPY data data
CMD ["sh", "ml/seed.sh"]
