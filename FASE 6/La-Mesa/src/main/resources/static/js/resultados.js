"use strict";
// Pantallas 07/07B (B02). Mejora progresiva: sin JavaScript se usa la lista con radios nativos.
// No guarda la selección ni consulta al servidor: elegir una mesa no la reserva ni la bloquea.
(() => {
  const grupo = document.querySelector("[data-mesas]");
  if (!grupo) return;
  const lista = grupo.querySelector("[data-lista]");
  const plano = grupo.querySelector("[data-plano]");
  const leyenda = grupo.querySelector("[data-leyenda]");
  const ayuda = grupo.querySelector("[data-ayuda-plano]");
  const selector = document.querySelector("[data-selector-vista]");
  const opciones = [...lista.querySelectorAll("[data-mesa]")];

  function construirPlano() {
    const zonas = new Map();
    plano.replaceChildren();
    for (const opcion of opciones) {
      const ubicacion = opcion.dataset.ubicacion;
      if (!zonas.has(ubicacion)) {
        const zona = document.createElement("section");
        zona.className = "plano-zona";
        const titulo = document.createElement("h3");
        titulo.textContent = ubicacion;
        const mesas = document.createElement("div");
        mesas.className = "plano-zona-mesas";
        zona.append(titulo, mesas);
        plano.append(zona);
        zonas.set(ubicacion, mesas);
      }
      zonas.get(ubicacion).append(opcion);
    }
  }

  function mostrar(vista) {
    const esPlano = vista === "plano";
    if (esPlano) construirPlano();
    else lista.append(...opciones);
    lista.hidden = esPlano;
    plano.hidden = !esPlano;
    leyenda.hidden = !esPlano;
    ayuda.hidden = !esPlano;
    for (const boton of selector.querySelectorAll("[data-vista]")) {
      boton.setAttribute("aria-pressed", String(boton.dataset.vista === vista));
    }
  }

  if (selector) {
    selector.hidden = false;
    for (const boton of selector.querySelectorAll("[data-vista]")) {
      boton.addEventListener("click", () => mostrar(boton.dataset.vista));
    }
  }

  const panel = document.querySelector("[data-panel]");
  if (!panel) return;
  const anuncio = panel.querySelector("[data-panel-anuncio]");
  const vacio = panel.querySelector("[data-panel-vacio]");
  const continuar = panel.querySelector("[data-continuar]");
  const resumenMovil = document.querySelector("[data-resumen-movil]");

  function actualizarPanel() {
    const elegido = grupo.querySelector(".mesa-radio:checked");
    const opcion = elegido && elegido.closest("[data-mesa]");
    for (const fila of panel.querySelectorAll("[data-panel-mesa]")) fila.hidden = !opcion;
    vacio.hidden = Boolean(opcion);
    if (resumenMovil) {
      resumenMovil.hidden = !opcion;
      if (opcion) {
        const personas = document.querySelector("#form-continuar [name=personas]").value;
        resumenMovil.querySelector("[data-resumen-texto]").textContent = "Mesa " + opcion.dataset.numero + " · " + personas + (Number(personas) === 1 ? " persona" : " personas");
      }
    }
    if (continuar) continuar.disabled = !opcion;
    if (continuar) continuar.textContent = opcion ? "Continuar con Mesa " + opcion.dataset.numero : "Continuar con la mesa seleccionada";

    if (!opcion) { anuncio.textContent = ""; return; }
    const capacidad = Number(opcion.dataset.capacidad);
    panel.querySelector("[data-campo=numero]").textContent = opcion.dataset.numero;
    panel.querySelector("[data-campo=ubicacion]").textContent = opcion.dataset.ubicacion;
    panel.querySelector("[data-campo=capacidad]").textContent = capacidad === 1 ? "1 persona" : capacidad + " personas";
    anuncio.textContent = "Mesa " + opcion.dataset.numero + " seleccionada";
  }

  grupo.addEventListener("change", actualizarPanel);
  // El navegador puede restaurar un radio marcado al volver atrás; se refleja sin presentarlo como reserva.
  window.addEventListener("pageshow", actualizarPanel);
  actualizarPanel();
})();
