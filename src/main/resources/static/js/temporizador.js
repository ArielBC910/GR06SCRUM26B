(() => {
    'use strict';

    const API_BLOQUES = '/api/bloques';
    const INTERVALO_PANTALLA_MS = 250;
    const INTERVALO_SINCRONIZACION_MS = 30000;
    const CLAVE_BLOQUE_DE_PESTANA = 'pomora.bloqueIniciadoEnPestana';

    const pantalla = document.getElementById('temporizador');
    const DURACION_INICIAL_SEGUNDOS = Number(pantalla.dataset.duracionInicialSegundos);
    const textos = {
        listo: document.getElementById('status').textContent,
        enCurso: pantalla.dataset.estadoEnCurso,
        completado: pantalla.dataset.estadoCompletado,
        tipo: document.getElementById('phaseName').textContent,
        bloqueEnCurso: pantalla.dataset.mensajeBloqueEnCurso,
        sinConexion: pantalla.dataset.mensajeSinConexion
    };
    const ui = {
        reloj: document.getElementById('clock'),
        estado: document.getElementById('status'),
        progreso: document.getElementById('progress'),
        iniciar: document.getElementById('start'),
        aviso: document.getElementById('notice')
    };

    let bloque = null;
    let finLocal = 0;
    let aviso = null;
    let sincronizacionEnCurso = null;
    let pantallaAnterior = '';

    function estaEnCurso() {
        return bloque !== null && bloque.estado === 'EN_CURSO';
    }

    function segundosRestantes() {
        if (!bloque) {
            return DURACION_INICIAL_SEGUNDOS;
        }
        if (!estaEnCurso()) {
            return 0;
        }
        return Math.max(0, Math.ceil((finLocal - performance.now()) / 1000));
    }

    function iniciadoEnEstaPestana() {
        return bloque !== null && sessionStorage.getItem(CLAVE_BLOQUE_DE_PESTANA) === String(bloque.id);
    }

    function formatear(segundos) {
        return String(Math.floor(segundos / 60)).padStart(2, '0') + ':' + String(segundos % 60).padStart(2, '0');
    }

    function textoDeEstado() {
        if (bloque?.estado === 'COMPLETADO') {
            return textos.completado;
        }
        return estaEnCurso() ? textos.enCurso : textos.listo;
    }

    function render() {
        const segundos = segundosRestantes();
        const avisoDeBloqueEnCurso = aviso === textos.bloqueEnCurso;
        const huella = [segundos, bloque?.estado, avisoDeBloqueEnCurso, iniciadoEnEstaPestana()].join();
        if (huella === pantallaAnterior) {
            return;
        }
        pantallaAnterior = huella;

        const reloj = formatear(segundos);
        ui.reloj.textContent = reloj;
        ui.estado.textContent = textoDeEstado();
        document.title = reloj + ' · ' + textos.tipo + ' — Pomora';

        const duracion = bloque ? bloque.duracionSegundos : DURACION_INICIAL_SEGUNDOS;
        const avance = 100 * (1 - segundos / duracion);
        const avanceActual = Number(ui.progreso.getAttribute('stroke-dashoffset'));
        ui.progreso.style.transitionDuration = estaEnCurso() && Math.abs(avanceActual - avance) < 1 ? '.95s' : '0s';
        ui.progreso.setAttribute('stroke-dashoffset', String(avance));
        ui.progreso.style.opacity = segundos ? '1' : '0';

        ui.iniciar.hidden = estaEnCurso() && (iniciadoEnEstaPestana() || avisoDeBloqueEnCurso);
    }

    function mostrarAviso(texto) {
        aviso = texto;
        ui.aviso.textContent = texto ?? '';
        ui.aviso.hidden = texto === null;
        render();
    }

    function aplicarBloque(datos) {
        bloque = datos;
        finLocal = datos ? performance.now() + datos.segundosRestantes * 1000 : 0;
        if (!estaEnCurso()) {
            sessionStorage.removeItem(CLAVE_BLOQUE_DE_PESTANA);
            mostrarAviso(null);
        } else if (aviso === textos.sinConexion) {
            mostrarAviso(null);
        }
        render();
    }

    function leerBloqueInicial() {
        const datos = pantalla.dataset;
        if (!datos.estado) {
            return null;
        }
        return {
            id: Number(datos.id),
            estado: datos.estado,
            duracionSegundos: Number(datos.duracionSegundos),
            segundosRestantes: Number(datos.segundosRestantes)
        };
    }

    async function consultarBloqueActual() {
        const respuesta = await fetch(API_BLOQUES + '/actual', {headers: {Accept: 'application/json'}});
        if (respuesta.status === 204) {
            return null;
        }
        if (!respuesta.ok) {
            throw new Error('Respuesta inesperada: ' + respuesta.status);
        }
        return respuesta.json();
    }

    function sincronizar() {
        if (!sincronizacionEnCurso) {
            sincronizacionEnCurso = consultarBloqueActual()
                .then(aplicarBloque)
                .catch(() => mostrarAviso(textos.sinConexion))
                .finally(() => sincronizacionEnCurso = null);
        }
        return sincronizacionEnCurso;
    }

    async function iniciarBloque() {
        ui.iniciar.disabled = true;
        try {
            const respuesta = await fetch(API_BLOQUES, {method: 'POST', headers: {Accept: 'application/json'}});
            if (respuesta.status === 201) {
                const datos = await respuesta.json();
                sessionStorage.setItem(CLAVE_BLOQUE_DE_PESTANA, String(datos.id));
                mostrarAviso(null);
                aplicarBloque(datos);
            } else if (respuesta.status === 409) {
                aplicarBloque(await respuesta.json());
                mostrarAviso(textos.bloqueEnCurso);
            } else {
                throw new Error('Respuesta inesperada: ' + respuesta.status);
            }
        } catch {
            mostrarAviso(textos.sinConexion);
        } finally {
            ui.iniciar.disabled = false;
        }
    }

    function actualizarPantalla() {
        render();
        if (estaEnCurso() && segundosRestantes() === 0) {
            sincronizar();
        }
    }

    ui.iniciar.addEventListener('click', iniciarBloque);
    document.addEventListener('visibilitychange', () => {
        if (!document.hidden) {
            sincronizar();
        }
    });
    window.addEventListener('pageshow', evento => {
        if (evento.persisted) {
            sincronizar();
        }
    });

    aplicarBloque(leerBloqueInicial());
    sincronizar();
    setInterval(actualizarPantalla, INTERVALO_PANTALLA_MS);
    setInterval(sincronizar, INTERVALO_SINCRONIZACION_MS);
})();
