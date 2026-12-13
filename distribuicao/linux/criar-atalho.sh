#!/bin/bash
# Cria o atalho do Inventy Stamp no menu de aplicativos e na Área de Trabalho.
PASTA="$(cd "$(dirname "$0")" && pwd)"
chmod +x "$PASTA/iniciar.sh"

ATALHO="$HOME/.local/share/applications/inventy-stamp.desktop"
mkdir -p "$(dirname "$ATALHO")"
cat > "$ATALHO" <<EOF
[Desktop Entry]
Type=Application
Name=Inventy Stamp
Comment=Sistema de gestão da Inventy Stamp
Exec="$PASTA/iniciar.sh"
Path=$PASTA
Icon=$PASTA/icon.png
Terminal=false
Categories=Office;
EOF
chmod +x "$ATALHO"

AREA_DE_TRABALHO="$(xdg-user-dir DESKTOP 2>/dev/null || echo "$HOME/Desktop")"
if [ -d "$AREA_DE_TRABALHO" ]; then
    cp "$ATALHO" "$AREA_DE_TRABALHO/"
    chmod +x "$AREA_DE_TRABALHO/inventy-stamp.desktop"
    # GNOME: marca o atalho como confiável para abrir com clique duplo
    gio set "$AREA_DE_TRABALHO/inventy-stamp.desktop" metadata::trusted true 2>/dev/null
fi

echo "Atalho criado no menu de aplicativos e na Área de Trabalho."
