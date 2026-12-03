FROM python:3.12-slim

# Spaces run the container as uid 1000.
RUN useradd -m -u 1000 user
WORKDIR /app
COPY --chown=user server/ server/
USER user

EXPOSE 7860
CMD ["python3", "-u", "server/fake_server.py", "--port", "7860"]
