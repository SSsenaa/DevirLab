(() => {
    const $ = (selector, root = document) => root.querySelector(selector);
    const $$ = (selector, root = document) => Array.from(root.querySelectorAll(selector));
    const params = new URLSearchParams(location.search);
    const sidebar = $('#sidebar');
    const menu = $('.menu-toggle');
    function setMenu(open) {
        sidebar.classList.toggle('open', open);
        menu.setAttribute('aria-expanded', String(open));
        $('.nav-scrim').hidden = !open;
    }
    menu?.addEventListener('click', () => setMenu(!sidebar.classList.contains('open')));
    $('.nav-scrim')?.addEventListener('click', () => setMenu(false));
    document.addEventListener('keydown', event => {
        if (event.key === 'Escape' && sidebar?.classList.contains('open')) {
            setMenu(false);
            menu.focus();
        }
    });
    $$('[data-open]').forEach(button => button.addEventListener('click', () => {
        if (sidebar.classList.contains('open')) setMenu(false);
        document.getElementById(button.dataset.open).showModal();
    }));
    $$('[data-close]').forEach(button => button.addEventListener('click', () => button.closest('dialog').close()));
    const grid = $('#card-grid');
    if (!grid) return;

    const cards = $$('.gallery-card', grid);
    const search = $('#site-search');
    const category = $('#category');
    const program = $('#program');
    const unit = $('#unit');
    const sort = $('#sort');
    const yearButtons = $$('#years button');
    const savedButton = $('.quick-saved');
    const normalize = text => text.toLocaleLowerCase('tr').normalize('NFD').replace(/\p{M}/gu, '').replaceAll('ı', 'i');
    const textOf = (selector, root) => $(selector, root)?.textContent.trim() || '';
    const lookup = new Map(cards.map(card => [card, normalize(card.textContent + ' ' + card.dataset.keywords)]));
    const saved = new Set();
    const saveKey = 'devirlab.saved-public-projects';
    try {
        const ids = JSON.parse(localStorage.getItem(saveKey) || '[]');
        if (Array.isArray(ids)) ids.forEach(id => saved.add(id));
    } catch { /* Storage can be unavailable in private browsing. */ }
    let savedOnly = params.get('kayitli') === '1';
    let year = '';
    search.value = params.get('q') || '';

    function render() {
        const term = normalize(search.value.trim());
        const sorted = [...cards].sort((a, b) => {
            if (sort.value === 'featured') return 0;
            if (sort.value === 'name') return textOf('.card-title', a).localeCompare(textOf('.card-title', b), 'tr');
            return (sort.value === 'latest' ? -1 : 1) * (Number(a.dataset.year) - Number(b.dataset.year));
        });
        let count = 0;
        for (const card of sorted) {
            const data = card.dataset;
            card.hidden = Boolean((year && year !== data.year) || (category.value && category.value !== data.category)
                || (program.value && !(data.programs || '').split('|').includes(program.value))
                || (unit.value && unit.value !== data.unit) || (savedOnly && !saved.has(data.id))
                || (term && !lookup.get(card).includes(term)));
            if (!card.hidden) count++;
            grid.append(card);
        }
        $('#result-count').textContent = '(' + count + ')';
        $('#no-results').hidden = count > 0;
        yearButtons.forEach(button => button.setAttribute('aria-pressed', String(button.dataset.year === year)));
        savedButton.classList.toggle('active', savedOnly);
        savedButton.setAttribute('aria-label', savedOnly ? 'Tüm projeleri göster' : 'Bu cihazda kaydedilen projeler');
    }

    function markSaved(card) {
        const selected = saved.has(card.dataset.id);
        const button = $('.save-card', card);
        button.setAttribute('aria-pressed', String(selected));
        button.setAttribute('aria-label', textOf('.card-title', card) + (selected ? ' · kayıtlardan çıkar' : ' · bu cihazda kaydet'));
        $('i', button).className = 'bi ' + (selected ? 'bi-bookmark-fill' : 'bi-bookmark');
    }

    const detail = $('#detail');
    for (const card of cards) {
        markSaved(card);
        $('.save-card', card).addEventListener('click', () => {
            const id = card.dataset.id;
            if (saved.has(id)) saved.delete(id);
            else saved.add(id);
            try { localStorage.setItem(saveKey, JSON.stringify([...saved])); } catch { /* Keep the current session's selection. */ }
            markSaved(card);
            render();
        });
        $('.card-title', card).addEventListener('click', () => {
            $('#detail-title').textContent = textOf('.card-title', card);
            $('.detail-tags', detail).replaceChildren($('.card-tags', card).cloneNode(true));
            $('.detail-body', detail).replaceChildren(...Array.from($('.card-detail', card).childNodes, node => node.cloneNode(true)));
            detail.showModal();
        });
    }
    detail.addEventListener('click', event => {
        const keyword = event.target.closest('.keyword-search');
        if (!keyword) return;
        detail.close();
        search.value = keyword.textContent.trim();
        render();
        $('#arsiv').scrollIntoView();
    });
    search.addEventListener('input', render);
    $('.searchbar').addEventListener('submit', event => {
        event.preventDefault();
        render();
        $('#arsiv').scrollIntoView();
    });
    [category, program, unit, sort].forEach(control => control.addEventListener('change', render));
    yearButtons.forEach(button => button.addEventListener('click', () => {
        year = button.dataset.year;
        render();
    }));
    savedButton.addEventListener('click', event => {
        event.preventDefault();
        savedOnly = !savedOnly;
        render();
        $('#arsiv').scrollIntoView();
    });
    $('#reset-filters')?.addEventListener('click', () => {
        year = search.value = category.value = program.value = unit.value = '';
        savedOnly = false;
        render();
    });
    const views = [$('#as-grid'), $('#as-list')];
    views.forEach((button, index) => button.addEventListener('click', () => {
        grid.classList.toggle('list', index === 1);
        views.forEach(control => control.setAttribute('aria-pressed', String(control === button)));
    }));
    const focusTargets = { kategori: category, program, birim: unit, yil: yearButtons[0] };
    const focusFilter = key => {
        setMenu(false);
        $('#arsiv').scrollIntoView();
        focusTargets[key]?.focus({preventScroll: true});
    };
    $$('a[href*="odak="]').forEach(link => link.addEventListener('click', event => {
        event.preventDefault();
        focusFilter(new URL(link.href).searchParams.get('odak'));
    }));
    render();
    // After "Kaydet" the page comes back with ?proje=<id>: show the same project's details again.
    const reopened = params.get('proje') && cards.find(card => card.dataset.id === params.get('proje'));
    if (reopened) {
        $('#arsiv').scrollIntoView();
        $('.card-title', reopened).click();
    } else if (focusTargets[params.get('odak')]) focusFilter(params.get('odak'));
    else if (search.value) $('#arsiv').scrollIntoView();
})();
