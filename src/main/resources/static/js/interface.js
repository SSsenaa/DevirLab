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
    $$('.sidebar nav a').forEach(link => link.addEventListener('click', () => setMenu(false)));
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
    // US-08: show the selected cover before saving and refuse files over 5 MB without sending them.
    const cover = $('#cover');
    if (cover) {
        const preview = $('.cover-field .cover img');
        const current = {src: preview.src, className: preview.className, alt: preview.alt};
        let selected = '';
        cover.addEventListener('change', () => {
            const file = cover.files[0];
            const tooLarge = Boolean(file) && file.size > 5 * 1024 * 1024;
            cover.setCustomValidity(tooLarge ? 'Görsel en fazla 5 MB olabilir.' : '');
            if (tooLarge) cover.reportValidity();
            URL.revokeObjectURL(selected);
            selected = file && !tooLarge ? URL.createObjectURL(file) : '';
            Object.assign(preview, selected ? {src: selected, className: '', alt: 'Seçtiğin kapak görseli'} : current);
        });
    }
    const scopeForm = document.querySelector('form.searchbar');
    const scopeSelect = scopeForm?.querySelector('select[name="koleksiyon"]');
    const search = $('#site-search');
    scopeSelect?.addEventListener('change', () => {
        scopeForm.requestSubmit();
    });
    scopeForm?.addEventListener('submit', event => {
        if (scopeSelect && scopeSelect.value !== document.body.dataset.collection) {
            if (!search.value.trim()) search.disabled = true;
            return;
        }

        event.preventDefault();
        render();
        document.querySelector('#arsiv')?.scrollIntoView();
    });
    window.addEventListener('pageshow', () => { search.disabled = false; });
    const grid = $('#card-grid');
    if (!grid) return;

    let cards = $$('.gallery-card', grid);
    const emptyState = document.querySelector('#no-results');
    const feedback = document.querySelector('#search-feedback');
    const resetSearch = document.querySelector('#reset-search');
    const exploreExamples = document.querySelector('#explore-examples');
    const initialQuery = (new URLSearchParams(location.search).get('q') || '').trim();
    let feedbackTimer;
    let feedbackRequest;
    let feedbackKey;
    const year = $('#year');
    const category = $('#category');
    const program = $('#program');
    const unit = $('#unit');
    const sort = $('#sort');
    const filterSelects = [year, category, program, unit].filter(Boolean);
    const savedButton = $('.quick-saved');
    const toolbarResetButton = $('#toolbar-reset-filters');
    const normalize = text => text.toLocaleLowerCase('tr').normalize('NFD').replace(/\p{M}/gu, '').replaceAll('ı', 'i');
    const textOf = (selector, root) => $(selector, root)?.textContent.trim() || '';
    const makeLookup = projectCards => new Map(projectCards.map(card => [card, normalize(
        (card.dataset.title || '') + ' ' + (card.dataset.summary || '') + ' ' + (card.dataset.keywords || '')
    )]));
    let lookup = makeLookup(cards);
    const saved = new Set();
    const saveKey = 'devirlab.saved-public-projects';
    try {
        const ids = JSON.parse(localStorage.getItem(saveKey) || '[]');
        if (Array.isArray(ids)) ids.forEach(id => saved.add(id));
    } catch { /* Storage can be unavailable in private browsing. */ }
    let savedOnly = params.get('kayitli') === '1';
    // "İncelediklerim": the projects whose details this account opened in this browser, newest first.
    const viewer = $('.site-chrome').dataset.viewer;
    const viewedKey = 'devirlab.viewed-projects.' + viewer;
    let viewed = [];
    try {
        const ids = JSON.parse((viewer && localStorage.getItem(viewedKey)) || '[]');
        if (Array.isArray(ids)) viewed = ids;
    } catch { /* Storage can be unavailable in private browsing. */ }
    let viewedOnly = Boolean(viewer) && params.get('incelenen') === '1';
    function rememberViewed(id) {
        if (!viewer) return;
        viewed = [id, ...viewed.filter(other => other !== id)].slice(0, 100);
        try { localStorage.setItem(viewedKey, JSON.stringify(viewed)); } catch { /* Keep the current session's list. */ }
    }
    const galleryName = $('#gallery-title span');
    const galleryNameText = galleryName.textContent;
    const noResults = $('#no-results h3');
    const collectionName = emptyState.dataset.collectionName || 'seçili koleksiyon';
    const collectionEmpty = emptyState.dataset.collectionEmpty === 'true';
    const campusEmpty = emptyState.dataset.campusEmpty === 'true';
    const noResultsText = collectionEmpty
        ? collectionName + ': Henüz gösterilecek proje yok'
        : 'Eşleşen proje bulunamadı';
    const resetButton = $('#reset-filters');
    search.value = params.get('q') || '';

    function updateSearchFeedback(text, visibleCount) {
        const query = text.trim().slice(0, 100);
        const key = JSON.stringify([query, visibleCount === 0]);
        if (feedbackKey === key) return;
        feedbackKey = key;
        clearTimeout(feedbackTimer);
        feedbackRequest?.abort();
        if (query === initialQuery && feedback.dataset.initial === undefined) {
            feedback.dataset.initial = 'used';
            return;
        }
        feedback.replaceChildren();
        if (!query || visibleCount !== 0) return;

        const url = new URL(resetSearch.href);
        url.searchParams.set('q', query);
        url.hash = '';
        feedbackTimer = setTimeout(async () => {
            const request = new AbortController();
            feedbackRequest = request;
            try {
                const response = await fetch(url, { signal: request.signal });
                if (!response.ok || feedbackKey !== key) return;
                const doc = new DOMParser().parseFromString(await response.text(), 'text/html');
                if (feedbackKey !== key) return;
                const source = doc.querySelector('#no-results:not([hidden]) #search-feedback');
                if (source) feedback.replaceChildren(...Array.from(source.childNodes,
                    node => document.importNode(node, true)));
            } catch (error) {
                if (error.name !== 'AbortError') console.warn('Arama önerisi yüklenemedi.');
            }
        }, 250);
    }

    function render() {
        const term = normalize(search.value.trim());
        const sorted = [...cards].sort((a, b) => {
            if (viewedOnly) return viewed.indexOf(a.dataset.id) - viewed.indexOf(b.dataset.id);
            if (sort.value === 'featured') return 0;
            if (sort.value === 'name') return textOf('.card-title', a).localeCompare(textOf('.card-title', b), 'tr');
            return (sort.value === 'latest' ? -1 : 1) * (Number(a.dataset.year) - Number(b.dataset.year));
        });
        let count = 0;
        for (const card of sorted) {
            const data = card.dataset;
            card.hidden = Boolean(
                (year?.value && year.value !== data.year)
                || (category?.value && category.value !== data.category)
                || (program?.value && !(data.programs || '').split('|').includes(program.value))
                || (unit?.value && unit.value !== data.unit)
                || (savedOnly && !saved.has(data.id))
                || (viewedOnly && !viewed.includes(data.id))
                || (term && !lookup.get(card).includes(term))
            );
            if (!card.hidden) count++;
            grid.append(card);
        }
        $('#result-count').textContent = '(' + count + ')';
        $('#no-results').hidden = count > 0;
        const nothingViewed = viewedOnly && !cards.some(card => viewed.includes(card.dataset.id));
        const typed = search.value.trim();
        const filtersActive = Boolean(
            year?.value || category?.value || program?.value || unit?.value || savedOnly || viewedOnly
        );
        filterSelects.forEach(select => {
            select.classList.toggle('is-active', Boolean(select.value));
        });
        noResults.textContent = nothingViewed
            ? 'Bu koleksiyonda henüz bir proje incelemedin'
            : (typed && count === 0
                ? '“' + typed + '” ile eşleşen proje bulunamadı'
                : (filtersActive && count === 0 ? 'Eşleşen proje bulunamadı' : noResultsText));
        resetSearch.hidden = !typed;
        if (toolbarResetButton) toolbarResetButton.hidden = !filtersActive;
        if (resetButton) {
            resetButton.hidden = !filtersActive;
            resetButton.textContent = nothingViewed ? 'Tüm projeleri göster' : 'Filtreleri temizle';
        }
        exploreExamples.hidden = Boolean(
            typed || document.body.dataset.collection !== 'kampus' || !campusEmpty
        );
        updateSearchFeedback(search.value, count);
        galleryName.textContent = viewedOnly ? 'İncelediklerim' : galleryNameText;
        document.body.dataset.page = viewedOnly ? 'viewed' : 'home';
        sort.hidden = viewedOnly;
        if (!viewedOnly && params.has('incelenen')) {
            // Leave the list in the address too, so its menu link opens it again.
            params.delete('incelenen');
            history.replaceState(null, '', location.pathname + (params.size ? '?' + params : '') + location.hash);
        }
        savedButton.classList.toggle('active', savedOnly);
        savedButton.setAttribute('aria-label', savedOnly ? 'Tüm projeleri göster' : 'Bu cihazda kaydedilen projeler');
    }

    function clearSearchQuery() {
        clearTimeout(feedbackTimer);
        feedbackRequest?.abort();

        const url = new URL(location.href);
        url.searchParams.delete('q');
        search.value = '';
        params.delete('q');
        history.replaceState(null, '', url.pathname + url.search + url.hash);
        feedbackKey = undefined;
        render();
        search.focus();
    }

    function markSaved(card) {
        const selected = saved.has(card.dataset.id);
        const button = $('.save-card', card);
        button.setAttribute('aria-pressed', String(selected));
        button.setAttribute('aria-label', textOf('.card-title', card) + (selected ? ' · kayıtlardan çıkar' : ' · bu cihazda kaydet'));
        $('i', button).className = 'bi ' + (selected ? 'bi-bookmark-fill' : 'bi-bookmark');
    }

    const detail = $('#detail');
    function bindCard(card) {
        markSaved(card);
        $('.save-card', card).addEventListener('click', () => {
            const id = card.dataset.id;
            if (saved.has(id)) saved.delete(id);
            else saved.add(id);
            try { localStorage.setItem(saveKey, JSON.stringify([...saved])); } catch { /* Keep the current session's selection. */ }
            markSaved(card);
            render();
        });
        const cardTitle = $('.card-title', card);
        cardTitle.addEventListener('click', event => {
            if (event.button !== 0 || event.ctrlKey || event.metaKey ||
                event.shiftKey || event.altKey) {
                return;
            }

            event.preventDefault();

            const detailLink = document.createElement('a');
            detailLink.href = cardTitle.href;
            detailLink.textContent = cardTitle.textContent.trim();
            $('#detail-title').replaceChildren(detailLink);
            $('.detail-tags', detail).replaceChildren($('.card-tags', card).cloneNode(true));
            $('.detail-body', detail).replaceChildren(
                ...Array.from($('.card-detail', card).childNodes, node => node.cloneNode(true))
            );
            detail.showModal();
            rememberViewed(card.dataset.id);
        });
    }
    cards.forEach(bindCard);

    async function loadCompleteCollection() {
        const url = new URL(resetSearch.href);
        url.hash = '';
        try {
            const response = await fetch(url);
            if (!response.ok) throw new Error('Arşiv isteği HTTP ' + response.status);
            const page = new DOMParser().parseFromString(await response.text(), 'text/html');
            const sourceGrid = page.querySelector('#card-grid');
            if (!sourceGrid) throw new Error('Arşiv yanıtında kart listesi bulunamadı.');

            cards = Array.from(sourceGrid.querySelectorAll('.gallery-card'),
                card => document.importNode(card, true));
            lookup = makeLookup(cards);
            grid.replaceChildren(...cards);
            cards.forEach(bindCard);
            render();
        } catch (error) {
            console.error('Arşiv kartları canlı arama için yüklenemedi.', error);
        }
    }

    detail.addEventListener('click', event => {
        const keyword = event.target.closest('.keyword-search');
        if (!keyword) return;
        detail.close();
        search.value = keyword.textContent.trim();
        render();
        $('#arsiv').scrollIntoView();
    });
    resetSearch.addEventListener('click', event => {
        event.preventDefault();
        clearSearchQuery();
    });
    search.addEventListener('input', () => {
        const query = search.value.trim();
        if (query) params.set('q', query);
        else params.delete('q');
        const url = new URL(location.href);
        if (query) url.searchParams.set('q', query);
        else url.searchParams.delete('q');
        history.replaceState(null, '', url.pathname + url.search + url.hash);
        render();
    });
    [...filterSelects, sort].filter(Boolean).forEach(control => control.addEventListener('change', render));
    savedButton.addEventListener('click', event => {
        event.preventDefault();
        savedOnly = !savedOnly;
        viewedOnly = false;
        render();
        $('#arsiv').scrollIntoView();
    });
    function resetAllFilters() {
        filterSelects.forEach(select => { select.value = ''; });
        savedOnly = viewedOnly = false;
        params.delete('kayitli');
        params.delete('incelenen');
        const url = new URL(location.href);
        url.searchParams.delete('kayitli');
        url.searchParams.delete('incelenen');
        history.replaceState(null, '', url.pathname + url.search + url.hash);
        clearTimeout(feedbackTimer);
        feedbackRequest?.abort();
        feedbackKey = undefined;
        render();
    }

    toolbarResetButton?.addEventListener('click', resetAllFilters);
    resetButton?.addEventListener('click', resetAllFilters);
    const views = [$('#as-grid'), $('#as-list')];
    views.forEach((button, index) => button.addEventListener('click', () => {
        grid.classList.toggle('list', index === 1);
        views.forEach(control => control.setAttribute('aria-pressed', String(control === button)));
    }));
    render();
    if (initialQuery) loadCompleteCollection();
    // After "Kaydet" the page comes back with ?proje=<id>: show the same project's details again.
    const reopened = params.get('proje') && cards.find(card => card.dataset.id === params.get('proje'));
    if (reopened) {
        $('#arsiv').scrollIntoView();
        $('.card-title', reopened).click();
    } else if (search.value || viewedOnly) $('#arsiv').scrollIntoView();
})();

// US-15, 17, 18: show how much of the limit is used under each text box.
document.querySelectorAll('form[data-char-count] textarea[maxlength]').forEach(area => {
    const counter = document.createElement('p');
    counter.className = 'char-count';
    counter.id = area.id + '-count';
    area.setAttribute('aria-describedby', counter.id);
    area.after(counter);
    const update = () => {
        counter.textContent = area.value.length + ' / ' + area.maxLength;
        counter.classList.toggle('near-limit', area.value.length >= area.maxLength * 0.9);
    };
    area.addEventListener('input', update);
    update();
});
