# Inventy Stamp — Sistema de Gestão

Sistema desktop de gestão interna para a estamparia **Inventy Stamp**.  
Permite comunicação entre os diferentes responsáveis da empresa, gerenciamento de pedidos, tarefas e demandas.

---

## Responsáveis e Acessos

| Responsável | Pedidos | Tarefas | Atendimento | Demandas |
|---|---|---|---|---|
| Atendimento | ✅ | ✅ | ✅ | ✅ |
| Produção | ✅ | ✅ | ❌ | ✅ |
| Bordado | ✅ | ❌ | ❌ | ✅ |
| Costura | ❌ | ❌ | ❌ | ✅ |
| Recursos | ❌ | ❌ | ❌ | ✅ |

---

## Funcionalidades

### Pedidos
- Resumo dos pedidos em cards organizados por prazo de entrega
- Cores de sinalização: 🔴 vermelho (entrega hoje), 🟡 amarelo (entrega amanhã), 🟢 verde (entrega futura)
- Filtro por tipo: bordado ou demais
- Legenda no topo com quantos pedidos estão fora do prazo (preto), para hoje (vermelho), em 1 a 2 dias (amarelo) e com folga (verde)
- Filtros por personalização, por **Notinha** e por **Nota Fiscal**; busca que ignora acentos
- Exibe valor, valor restante (pagamento parcial) e prazo
- Edição clicando direto na informação do card (nome, telefone, tipo, entrega, valor, resta, pagamento, atendente, anotações)
- Botões **Notinha** e **NF** ao lado do WhatsApp: marcam/desmarcam se o pedido precisa de notinha ou nota fiscal
- Pedidos fora do prazo ganham o campo **"O que falta?"**, editável no próprio card
- Geração da notinha (imagem copiada para colar no WhatsApp) e impressão de etiqueta

### Atendimento
- Formulário completo de cadastro de pedidos
- Campos: cliente, telefone, anotações, tipo de personalização, datas, valor e pagamento
- Campo "Resta" aparece automaticamente ao selecionar pagamento parcial
- Tarefas automáticas criadas ao salvar: "Fazer layout", "Fazer arquivo", "Dobrar"

### Tarefas
- Visível para Atendimento e Produção
- Exibe tarefas vinculadas a pedidos
- Marcar como concluída, editar e remover

### Demandas
- Acessível por todos os responsáveis
- Envio de demandas para Costura ou Recursos (conforme perfil)
- Lista de demandas recebidas com status de conclusão

---

## Tecnologias

- **Java 21**
- **JavaFX 21.0.11** — interface gráfica (vai dentro do jar; não precisa instalar o SDK)
- **MySQL** — banco de dados compartilhado
- **Maven** — gerenciamento de dependências

---

## Estrutura do Projeto

```
src/main/java/com/inventystamp/
├── model/       → Classes de dados (Pedido, DemandaPedido, EstatisticasMes...)
├── dao/         → Acesso ao banco de dados
├── controller/  → Regras de negócio entre telas e banco
├── view/        → Telas da aplicação (JavaFX, montadas em código)
├── util/        → Configuração, conexão, migração do banco, utilitários
├── Launcher.java → Ponto de entrada do jar
└── MainApp.java  → Tela inicial e menu
distribuicao/    → Arquivos que acompanham cada versão (config, scripts Windows e Linux)
database/        → Scripts SQL (migração e criação do banco de teste)
empacotar.sh     → Gera as versões Windows e Linux em dist/
```

---

## Configuração (config.properties)

O banco de dados e a senha das Estatísticas ficam no arquivo `config.properties`, na mesma pasta do
`inventy-stamp.jar`. O modelo é `distribuicao/config.properties.modelo` e já vem com:

- o **banco de teste** (`inventy_stamp_teste` em localhost) **ativo**;
- o **banco da loja** (`inventy_stamp` no servidor da loja) **comentado** com `#`.

Para trocar de banco, comente as 3 linhas `db.*` de um e descomente as do outro.

O aplicativo procura o arquivo, nesta ordem: `-Dinventy.config=/caminho/config.properties`, a pasta em que
foi iniciado e a pasta do jar. Na raiz do projeto, `config.properties` (ignorado pelo Git) serve para o
desenvolvimento.

### Banco de dados

Ao abrir, o aplicativo cria sozinho as colunas que a versão precisa (`pedidos.o_que_falta` e
`pedidos.concluido_em` na 1.1.0). Se o usuário do banco não tiver permissão de `ALTER`, aparece um aviso:
rode `database/migracao-1.1.0.sql` com um usuário administrador.

Para montar um banco de teste do zero: `database/criar-banco-teste.sql`.

---

## Como Rodar

### Desenvolvimento
```bash
mvn javafx:run        # usa o config.properties da raiz do projeto
```

### Gerar as versões (Windows e Linux)
```bash
./empacotar.sh
```
Gera `dist/inventy-stamp-<versão>-windows.zip` e `dist/inventy-stamp-<versão>-linux.zip`. A versão vem do
`<version>` do `pom.xml`. Cada zip tem a pasta `inventy-stamp/` com o jar (com o JavaFX do sistema certo
dentro), o `config.properties` e os scripts.

### Instalar nas máquinas
É preciso ter o **Java 21** instalado.

- **Windows:** extraia a pasta, ajuste o `config.properties`, rode `criar-atalho.vbs` uma vez e abra pelo
  atalho (ou `iniciar.vbs`). Se o JavaFX SDK antigo estiver em `C:\javafx-sdk`, ele continua sendo usado.
- **Linux:** extraia a pasta, ajuste o `config.properties`, rode `./criar-atalho.sh` uma vez e abra pelo
  menu/atalho (ou `./iniciar.sh`). Mensagens de erro ficam em `inventy-stamp.log`.

---

## Status do Projeto

🚧 Em desenvolvimento

---

*Desenvolvido para uso interno da Inventy Stamp.*