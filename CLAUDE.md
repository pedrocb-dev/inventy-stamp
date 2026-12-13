# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Layout of the workspace

`ClaudeLoja/` is not itself a repo. The source (and the git repo) is `Loja_inventy_stamp/inventy-stamp/`. The sibling `ClaudeLoja/inventy-stamp/` is an old deployed copy (1.0 jar + scripts) — don't edit it as source.

## What it is

Desktop app (Java 21, JavaFX 21.0.11, MySQL via mysql-connector-j) for a custom-printing shop ("estamparia"). Several workstations (Windows and Linux) share one MySQL database. UI text, identifiers and comments are in Brazilian Portuguese; keep that convention.

## Commands

- Run from source: `mvn javafx:run` (reads `./config.properties`, git-ignored; copy it from `distribuicao/config.properties.modelo`).
- Build: `mvn package` → `target/inventy-stamp.jar` (shaded, main class `Launcher`, JavaFX natives for the build OS only).
- Release both platforms: `./empacotar.sh` → `dist/inventy-stamp-<version>-{windows,linux}.zip`. It runs `mvn package -Djavafx.platform=win|linux` so each jar carries the right JavaFX natives; version comes from `<version>` in `pom.xml` (also shown in the app via filtered `versao.properties`).
- There are no real tests (`src/test/java/org/example` is a stub) and no linter.

## Architecture

Package `com.inventystamp`, no FXML — all screens are built in code with inline `setStyle(...)` CSS.

- `Launcher` (jar entry point; must not extend `Application` so `java -jar` works with JavaFX on the classpath) → `MainApp` (start screen, sidebar via `mostrarTela`, password gate for Estatísticas, runs `MigracaoDB` on startup).
- `view/` — `AtendimentoView` (new-order form + drafts + optional demand; switches between side-by-side and stacked layout by width), `PedidosView` (order cards and the Demandas tab; info on cards is edited by clicking it, no edit form), `EstatisticasView` (monthly KPIs + charts).
- `controller/` — business rules. `PedidoController` has one method per inline edit; they call `PedidoDAO.atualizarCampos(id, Map)`, which updates only the given whitelisted columns so a stale in-memory `Pedido` from one station never overwrites another station's changes. Don't reintroduce full-row updates for card edits.
- `dao/` — plain JDBC, a new connection per call via `ConexaoDB.getConexao()`.
- `util/` — `Config` (finds `config.properties`: `-Dinventy.config`, then working dir, then jar dir), `ConexaoDB` (`db.*` keys, optional `db.alternativo.*` fallback), `MigracaoDB` (adds missing columns at startup), `Texto` (accent-insensitive `normalizar` for every search, phone mask, money parsing), `Sistema` (OS differences: WhatsApp opens `whatsapp://` on Windows, WhatsApp Web on Linux).

## Database gotchas

- There is no authoritative schema in the repo. `database/criar-banco-teste.sql` is inferred from the DAOs; `database/migracao-<version>.sql` mirrors what `MigracaoDB` applies. When adding a column, add it to both `MigracaoDB.COLUNAS` and a migration script, and read it tolerantly (see `PedidoDAO.mapear`) in case the migration couldn't run.
- Column names predate renames: `precisa_cupomfiscal` is the "Notinha" flag, `precisa_nf` is Nota Fiscal. `dtf_montado` and table `pecas_por_pedido` are no longer used but still exist.
- `estatisticas_mes` is accumulated on order completion (`EstatisticaDAO.salvarOuAtualizar` adds to the month row); per-month order counts are computed from `pedidos` (`EstatisticaController.resumirMes`, using `concluido_em`, falling back to `data_entrega` for orders completed before 1.1.0).
- Overdue/deadline colors come from `PedidosView.FaixaPrazo` (black = past due, red = today, yellow = 1–2 days, green = later); the "O que falta?" field only shows for black cards. Demand cards (`demandas_pedido`) deliberately do NOT use these colors.
- Demands are always tied to an order: the list hides demands whose order is `PRONTO`, and `PedidoController.removerPedido` deletes the order's demands before the order (prod schema may or may not have an FK/cascade).
- `pedidos.no_cesto` (1.2.0) backs the "Pedido no Cesto" toggle; it doesn't hide the card.
- `AtendimentoView` block sizes (SplitPane dividers, Anotação height) are persisted per machine with `java.util.prefs` under node `com/inventystamp/view/atender`.
