# Página web de demandas (fase 1)

Página **somente leitura**, aberta no navegador do celular **dentro do Wi-Fi da loja**, que lista as demandas (destinatário, texto, cliente e data de entrega do pedido), filtra por destinatário e se atualiza sozinha a cada 60 segundos.

É um programa **separado** do app desktop: a classe `com.inventystamp.web.ServidorWeb`, que roda a partir do mesmo `inventy-stamp.jar`, mas com outro script de início (`iniciar-web.vbs`). O app desktop não muda de comportamento.

## Como funciona

| Parte | Arquivo |
|---|---|
| Servidor HTTP (embutido no Java), rotas e cabeçalhos de segurança | `src/main/java/com/inventystamp/web/ServidorWeb.java` |
| Código de acesso, sessões e bloqueio por tentativas | `src/main/java/com/inventystamp/web/ControleAcesso.java` |
| Leitura e validação das chaves `web.*` | `src/main/java/com/inventystamp/web/ConfiguracaoWeb.java` |
| Consulta SQL (somente leitura) | `src/main/java/com/inventystamp/dao/DemandaWebDAO.java` |
| Conexão com o usuário MySQL próprio | `src/main/java/com/inventystamp/util/ConexaoWebDB.java` |
| Página (HTML, CSS, JS, manifesto, ícones) | `src/main/resources/web/` |
| Usuário MySQL somente leitura | `database/04-usuario-web-demandas.sql` |
| Scripts do Windows | `src/distribuicao/iniciar-web.vbs`, `src/distribuicao/parar-web.bat` |

## Instalar no computador servidor da loja (Windows)

O computador servidor é o que já roda o MySQL. O Java 21 precisa estar instalado (o mesmo usado pelo app desktop).

### 1. Gerar o .jar

No computador de desenvolvimento, na pasta do projeto, na branch `web-demandas`:

```
mvn clean package -DskipTests
```

O arquivo gerado é `target/inventy-stamp.jar`. Para o servidor web, tanto faz se ele foi gerado no Linux ou no Windows (o servidor web não usa o JavaFX).

### 2. Criar a pasta do servidor web

No computador servidor, crie a pasta `C:\inventy-web` e copie para ela:

- `inventy-stamp.jar` (do passo 1);
- `iniciar-web.vbs` e `parar-web.bat` (de `src/distribuicao/`).

Use uma pasta **separada** da do app desktop, para que o servidor web tenha um `config.properties` só dele, sem a senha do usuário do app desktop.

### 3. Criar o usuário MySQL somente leitura

1. Copie `database\04-usuario-web-demandas.sql` para o computador servidor.
2. Abra o arquivo no Bloco de Notas e:
   - troque `Exemplo-Web-Troque-2026` por uma senha forte e só sua;
   - troque `inventy_stamp_demo` (2 vezes) pelo nome do banco da loja.
3. Salve e rode no Prompt de Comando (ele pede a senha do root do MySQL):

```
mysql -u root -p < C:\inventy-web\04-usuario-web-demandas.sql
```

Se o comando `mysql` não for reconhecido, use o caminho completo, por exemplo `"C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe"`.

No fim, ele mostra três linhas `GRANT`: uma `USAGE` e duas `SELECT (...)`. Depois disso, **apague** a cópia do `.sql` do servidor, porque ela contém a senha.

### 4. Criar o config.properties do servidor web

Em `C:\inventy-web`, crie o arquivo `config.properties` (no Bloco de Notas, em "Salvar como", escolha "Todos os arquivos" e a codificação UTF-8) com **somente** estas linhas, ajustadas:

```
web.endereco=0.0.0.0
web.porta=8080
web.codigo.acesso=TROQUE-por-um-codigo-da-loja
web.destinatarios=MARCO,SIMONE
web.sessao.horas=12
web.login.max.tentativas=5
web.login.bloqueio.minutos=15
web.db.url=jdbc:mysql://localhost:3306/NOME_DO_BANCO_DA_LOJA?useSSL=false&serverTimezone=America/Sao_Paulo&allowPublicKeyRetrieval=true
web.db.usuario=inventy_web
web.db.senha=A-SENHA-QUE-VOCE-COLOCOU-NO-PASSO-3
```

- `web.codigo.acesso`: pelo menos 8 caracteres. Prefira algo longo, como 3 palavras e um número. O servidor não inicia com o código de exemplo.
- `web.db.url` usa `localhost`, porque o usuário `inventy_web` só entra a partir do próprio computador servidor.

### 5. Iniciar o servidor web

Dê dois cliques em `C:\inventy-web\iniciar-web.vbs`. Nenhuma janela abre. Confira o arquivo `C:\inventy-web\servidor-web.log`: a última linha deve ser

```
Servidor de demandas iniciado na porta 8080 (destinatários: MARCO, SIMONE).
```

Se aparecer `NÃO INICIADO`, a mensagem diz o que falta no `config.properties`.

Se o Windows mostrar o aviso do Firewall para o "OpenJDK Platform binary" / "Java", marque **somente "Redes privadas"** e clique em Permitir. **Nunca** marque "Redes públicas".

Para iniciar junto com o Windows: aperte `Win + R`, digite `shell:startup` e Enter. Na pasta que abrir, clique com o botão direito, escolha Novo, depois Atalho, e aponte para `C:\inventy-web\iniciar-web.vbs`.

Para parar: dois cliques em `parar-web.bat` (ele fecha só o servidor web, não o app desktop).

### 6. Liberar a porta no Firewall do Windows, só para a rede local

1. Confirme que a rede do servidor está como **Privada**: Configurações, Rede e Internet, Ethernet (ou Wi-Fi), Tipo de perfil de rede: **Privada**.
2. Abra o **PowerShell como administrador**: menu Iniciar, digite `PowerShell`, botão direito, "Executar como administrador".
3. Cole o comando abaixo:

```
New-NetFirewallRule -DisplayName "Inventy Demandas Web (rede local)" -Direction Inbound -Protocol TCP -LocalPort 8080 -RemoteAddress LocalSubnet -Profile Private -Action Allow
```

Isso libera a porta 8080 **apenas** para aparelhos da mesma rede local (`LocalSubnet`) e apenas quando a rede é Privada.

Para remover a regra depois:

```
Remove-NetFirewallRule -DisplayName "Inventy Demandas Web (rede local)"
```

> **NÃO abra a porta 8080 no roteador.** Não crie "redirecionamento de porta", "port forwarding", "servidor virtual" nem "DMZ" para este computador. A página foi feita para funcionar **só dentro do Wi-Fi da loja**. O acesso de fora fica para a fase 2, com HTTPS (Tailscale).

### 7. Abrir no celular

1. Descubra o IP do computador servidor: no Prompt de Comando, rode `ipconfig` e anote o "Endereço IPv4" da placa conectada à rede da loja (algo como `192.168.x.x`).
2. Com o celular **no Wi-Fi da loja**, abra no navegador: `http://IP-DO-SERVIDOR:8080` (por exemplo, `http://192.168.0.10:8080`).
3. Digite o código de acesso.
4. Para adicionar à tela inicial:
   - **Android (Chrome):** menu ⋮, "Adicionar à tela inicial".
   - **iPhone (Safari):** botão Compartilhar, "Adicionar à Tela de Início". No iPhone, o atalho guarda a sessão à parte: digite o código mais uma vez ao abrir pelo atalho.

Dica: reserve um IP fixo para o computador servidor no roteador (reserva de DHCP). Assim o endereço do atalho não muda.

## Riscos que continuam existindo na fase 1

- **HTTP sem criptografia.** O código de acesso e o conteúdo das demandas (nome do cliente e texto) trafegam **sem criptografia** pelo Wi-Fi. Alguém conectado ao mesmo Wi-Fi, com ferramentas de captura, pode ler o código ou a lista. Por isso:
  - use uma senha forte no Wi-Fi (WPA2 ou WPA3) e não a compartilhe com clientes;
  - se a loja oferece Wi-Fi para clientes, ele deve ser uma **rede de convidados separada**, isolada da rede dos computadores;
  - troque o `web.codigo.acesso` se suspeitar que ele vazou (e reinicie o servidor web: todas as sessões caem).
- **Quem conhece o código vê as demandas.** O código é o mesmo para todos. Se alguém sair da equipe, troque o código.
- **O celular logado mostra as demandas** a quem pegar o aparelho desbloqueado, até a sessão expirar (`web.sessao.horas`). Use "Sair" em celulares compartilhados.
- **Bloqueio geral.** Se alguém na rede errar o código muitas vezes, o login pode ficar bloqueado para todos por alguns minutos. Quem já estava conectado continua vendo a página.
- **O servidor web roda com o usuário do Windows que o iniciou.** Prefira um usuário sem privilégios de administrador.

## Fase 2 (ainda não feita)

- **Acesso de fora da loja, com HTTPS, via Tailscale:** instalar o Tailscale no servidor e nos celulares autorizados e publicar a página com `tailscale serve` (HTTPS com certificado válido, só para aparelhos da sua rede Tailscale), **sem abrir porta no roteador**. Com isso, o código e os dados passam a trafegar criptografados.
- No código, para a fase 2:
  - marcar o cookie como `Secure` e enviar o cabeçalho `Strict-Transport-Security`;
  - aceitar a origem `https://` na verificação do login (hoje só `http://`);
  - fazer o servidor escutar só em `127.0.0.1` quando o Tailscale for a porta de entrada.
- **Notificações** de demanda nova (por exemplo, Web Push, que exige HTTPS e um service worker; ou uma mensagem automática), filtradas por destinatário.
- Opcional: um código por pessoa, em vez de um código único, para poder desativar o acesso de uma pessoa sem trocar o de todos.
