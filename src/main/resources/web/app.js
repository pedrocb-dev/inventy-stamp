'use strict';

/*
 * Página de demandas (somente leitura).
 *
 * Segurança: todo texto vindo do servidor é colocado na página com
 * textContent, que nunca interpreta HTML. Não use innerHTML aqui.
 */
(function () {
  var INTERVALO_MS = 60000;
  var CHAVE_FILTRO = 'inventy.filtroDemandas';
  var TODOS = 'TODOS';
  var DIAS = ['dom', 'seg', 'ter', 'qua', 'qui', 'sex', 'sáb'];

  var lista = document.getElementById('lista');
  var filtros = document.getElementById('filtros');
  var status = document.getElementById('status');

  var filtro = lerFiltroSalvo();
  var carregando = false;
  var destinatariosAtuais = '';

  function lerFiltroSalvo() {
    try {
      return localStorage.getItem(CHAVE_FILTRO) || TODOS;
    } catch (e) {
      return TODOS;
    }
  }

  function salvarFiltro(valor) {
    try {
      localStorage.setItem(CHAVE_FILTRO, valor);
    } catch (e) {
      // navegador sem armazenamento local: o filtro só não é lembrado
    }
  }

  function el(tag, classe, texto) {
    var e = document.createElement(tag);
    if (classe) e.className = classe;
    if (texto !== undefined && texto !== null) e.textContent = String(texto);
    return e;
  }

  function doisDigitos(n) {
    return (n < 10 ? '0' : '') + n;
  }

  /** "2026-12-15" -> Date local (sem fuso), ou null. */
  function lerData(iso) {
    var m = /^(\d{4})-(\d{2})-(\d{2})/.exec(iso || '');
    return m ? new Date(Number(m[1]), Number(m[2]) - 1, Number(m[3])) : null;
  }

  function textoEntrega(iso) {
    var data = lerData(iso);
    if (!data) return 'Entrega: sem data';
    var hoje = new Date();
    hoje = new Date(hoje.getFullYear(), hoje.getMonth(), hoje.getDate());
    var dias = Math.round((data - hoje) / 86400000);
    var texto = 'Entrega: ' + DIAS[data.getDay()] + ', ' + doisDigitos(data.getDate()) + '/'
      + doisDigitos(data.getMonth() + 1) + '/' + data.getFullYear();
    if (dias === 0) texto += ' (hoje)';
    else if (dias === 1) texto += ' (amanhã)';
    else if (dias < 0) texto += ' (passou)';
    return texto;
  }

  function textoCriada(iso) {
    var m = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2})/.exec(iso || '');
    return m ? 'Criada em ' + m[3] + '/' + m[2] + ' às ' + m[4] + ':' + m[5] : '';
  }

  function montarFiltros(destinatarios) {
    var chave = destinatarios.join(',');
    if (chave === destinatariosAtuais) {
      marcarFiltro();
      return;
    }
    destinatariosAtuais = chave;
    filtros.textContent = '';
    [TODOS].concat(destinatarios).forEach(function (nome) {
      var b = el('button', 'chip', nome === TODOS ? 'Todas' : nome);
      b.type = 'button';
      b.dataset.valor = nome;
      b.addEventListener('click', function () {
        if (filtro === nome) return;
        filtro = nome;
        salvarFiltro(nome);
        marcarFiltro();
        carregar();
      });
      filtros.appendChild(b);
    });
    marcarFiltro();
  }

  function marcarFiltro() {
    Array.prototype.forEach.call(filtros.children, function (b) {
      var ativo = b.dataset.valor === filtro;
      b.classList.toggle('ativo', ativo);
      b.setAttribute('aria-pressed', ativo ? 'true' : 'false');
    });
  }

  function montarLista(demandas) {
    lista.textContent = '';
    if (!demandas.length) {
      lista.appendChild(el('p', 'vazio', 'Nenhuma demanda.'));
      return;
    }
    demandas.forEach(function (d) {
      var card = el('article', 'card');
      var topo = el('div', 'card-topo');
      topo.appendChild(el('span', 'destinatario', d.destinatario));
      topo.appendChild(el('span', 'entrega', textoEntrega(d.entrega)));
      card.appendChild(topo);
      card.appendChild(el('h2', 'cliente', d.cliente || 'Cliente sem nome'));
      card.appendChild(el('p', 'texto', d.texto));
      var criada = textoCriada(d.criadaEm);
      if (criada) card.appendChild(el('p', 'criada', criada));
      lista.appendChild(card);
    });
  }

  function mostrarStatus(texto, erro) {
    status.textContent = texto;
    status.classList.toggle('erro', !!erro);
  }

  function horaAgora() {
    var d = new Date();
    return doisDigitos(d.getHours()) + ':' + doisDigitos(d.getMinutes());
  }

  function carregar() {
    if (carregando) return;
    carregando = true;
    var pedido = filtro;
    var url = '/api/demandas' + (pedido !== TODOS ? '?destinatario=' + encodeURIComponent(pedido) : '');

    fetch(url, { credentials: 'same-origin', cache: 'no-store', headers: { 'Accept': 'application/json' } })
      .then(function (r) {
        if (r.status === 401) {
          window.location.href = '/login';
          return null;
        }
        if (r.status === 400 && pedido !== TODOS) {
          // Filtro salvo que não existe mais: volta para "Todas".
          filtro = TODOS;
          salvarFiltro(TODOS);
          return null;
        }
        if (!r.ok) throw new Error('HTTP ' + r.status);
        return r.json();
      })
      .then(function (dados) {
        if (!dados) return;
        if (pedido !== filtro) return; // o filtro mudou enquanto carregava; recarrega abaixo
        montarFiltros(Array.isArray(dados.destinatarios) ? dados.destinatarios : []);
        var demandas = Array.isArray(dados.demandas) ? dados.demandas : [];
        montarLista(demandas);
        var qtd = demandas.length === 1 ? '1 demanda' : demandas.length + ' demandas';
        mostrarStatus(qtd + ' · atualizado às ' + horaAgora(), false);
      })
      .catch(function () {
        mostrarStatus('Sem conexão com o servidor da loja. Nova tentativa em 1 minuto.', true);
      })
      .then(function () {
        carregando = false;
        if (pedido !== filtro) carregar();
      });
  }

  carregar();
  setInterval(carregar, INTERVALO_MS);
  document.addEventListener('visibilitychange', function () {
    if (document.visibilityState === 'visible') carregar();
  });
})();
