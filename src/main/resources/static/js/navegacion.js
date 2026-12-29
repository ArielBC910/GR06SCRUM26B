(() => {
    'use strict';

    const body = document.body;
    const openNav = document.getElementById('openNav');
    const shut = document.getElementById('shut');
    const railToggle = document.getElementById('railToggle');
    const sky = document.getElementById('sky');

    function alternarBarraLateral() {
        const compacta = body.classList.toggle('compact');
        railToggle.title = compacta ? 'Expandir barra lateral' : 'Contraer barra lateral';
        railToggle.setAttribute('aria-label', railToggle.title);
        railToggle.setAttribute('aria-expanded', String(!compacta));
    }

    function mostrarMenu(abierto) {
        body.classList.toggle('open', abierto);
        openNav.setAttribute('aria-expanded', String(abierto));
        if (abierto) {
            shut.focus();
        } else if (openNav.offsetWidth) {
            openNav.focus();
        }
    }

    function dibujarPaisaje() {
        let semilla = 77;
        const aleatorio = () => (semilla = semilla * 16807 % 2147483647) / 2147483647;
        const colores = ['#e2d8fa', '#d2c2f4', '#baa7ea', '#a28cde', '#8671c8'];
        let paisaje = '<svg width="100%" height="100%" viewBox="0 0 1440 480" preserveAspectRatio="none">'
            + '<ellipse cx="1190" cy="160" rx="64" ry="64" fill="#fff7e4"/>';
        for (const [x, y] of [[119, 110], [303, 51], [1062, 88], [1322, 137]]) {
            paisaje += '<path fill="white" opacity=".68" transform="translate(' + x + ' ' + y + ')" '
                + 'd="M-65 0Q-56 -11 -29 -12Q-14 -36 11 -17Q27 -19 35 -9Q53 -10 71 0Z"/>';
        }
        colores.forEach((color, i) => {
            const altura = x => 152 + i * 68 + Math.sin(x / 135 + i * 2) * 36 + Math.sin(x / 62 + i) * 9
                + Math.sin(x * Math.PI / 1440) * 100;
            const cresta = Array.from({length: 145}, (_, j) => 'L' + j * 10 + ' ' + altura(j * 10)).join(' ');
            paisaje += '<path fill="' + color + '" d="M0 500 ' + cresta + ' V500Z"/>';
            if (i === 0) {
                return;
            }
            for (let j = 0; j < 300; j++) {
                const x = aleatorio() * 1440;
                const tamano = (aleatorio() ** 3 + .1) * i * 26 * (.2 + Math.abs(x - 720) / 720);
                paisaje += '<path fill="' + color + '" transform="translate(' + x + ' ' + (altura(x) + 6)
                    + ') scale(' + tamano / 100 + ')" '
                    + 'd="M0 -100L-12 -61L-6 -65L-19 -36L-10 -40L-24 0H24L10 -40L19 -36L6 -65L12 -61Z"/>';
            }
        });
        sky.innerHTML = paisaje + '</svg>';
    }

    function ajustarLuna() {
        sky.querySelector('ellipse').setAttribute('ry', 64 * sky.clientWidth / (3 * sky.clientHeight));
    }

    railToggle.addEventListener('click', alternarBarraLateral);
    openNav.addEventListener('click', () => mostrarMenu(true));
    shut.addEventListener('click', () => mostrarMenu(false));
    document.getElementById('veil').addEventListener('click', () => mostrarMenu(false));
    document.getElementById('navTemporizador').addEventListener('click', () => mostrarMenu(false));
    document.addEventListener('keydown', evento => {
        if (evento.key === 'Escape' && body.classList.contains('open')) {
            mostrarMenu(false);
        }
    });

    dibujarPaisaje();
    ajustarLuna();
    window.addEventListener('resize', ajustarLuna);
})();
