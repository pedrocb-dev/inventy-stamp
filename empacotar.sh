#!/bin/bash
# Gera as versões do Inventy Stamp para Windows e Linux em dist/:
#
#   dist/inventy-stamp-<versão>-windows.zip
#   dist/inventy-stamp-<versão>-linux.zip
#
# Cada zip tem a pasta inventy-stamp/ pronta para copiar nas máquinas: o jar (com o JavaFX
# do sistema certo dentro), o config.properties e os scripts de iniciar/criar atalho.
# A versão vem do <version> do pom.xml.
set -euo pipefail
cd "$(dirname "$0")"

VERSAO=$(sed -n 's:^  <version>\(.*\)</version>.*:\1:p' pom.xml | head -1)
DIST=dist
rm -rf "$DIST"
mkdir -p "$DIST"

empacotar() {
    local so=$1 plataforma_javafx=$2
    echo ">> Gerando versão $so ($VERSAO)..."
    mvn -q clean package -Djavafx.platform="$plataforma_javafx"

    local raiz="$DIST/inventy-stamp-$VERSAO-$so"
    local pasta="$raiz/inventy-stamp"
    mkdir -p "$pasta"
    cp target/inventy-stamp.jar "$pasta/"
    # config.local.properties (fora do Git) tem as senhas reais; sem ele vai o modelo, para preencher.
    if [ -f distribuicao/config.local.properties ]; then
        cp distribuicao/config.local.properties "$pasta/config.properties"
    else
        cp distribuicao/config.properties.modelo "$pasta/config.properties"
    fi
    cp -r "distribuicao/$so/." "$pasta/"

    if [ "$so" = "windows" ]; then
        # Bloco de Notas e Windows Script Host esperam quebras de linha CRLF
        for f in "$pasta"/*.vbs "$pasta"/config.properties; do
            sed -i 's/\r*$/\r/' "$f"
        done
    else
        chmod +x "$pasta"/*.sh
    fi

    (cd "$raiz" && zip -qr "../inventy-stamp-$VERSAO-$so.zip" inventy-stamp)
    echo "   $DIST/inventy-stamp-$VERSAO-$so.zip"
}

empacotar windows win
empacotar linux linux   # por último, para o target/ ficar com o jar do sistema de desenvolvimento

echo ">> Pronto."
