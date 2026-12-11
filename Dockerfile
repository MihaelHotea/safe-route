FROM ubuntu:latest
LABEL authors="hotea"

ENTRYPOINT ["top", "-b"]