#!/bin/bash
# Inicia o Inventy Stamp. Mensagens e erros ficam em inventy-stamp.log, nesta pasta.
cd "$(dirname "$0")" || exit 1
exec java -jar inventy-stamp.jar "$@" >> inventy-stamp.log 2>&1
