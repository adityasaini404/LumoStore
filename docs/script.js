// ==========================================
// 1. REAL MATERIAL 3 THEME ENGINE (4 LUMO PALETTES)
// ==========================================
const LUMO_THEMES = {
    nocturne: { name: 'Lumo Nocturne', primary: 0x938BFF, secondary: 0x38D4F5, bg: '#090B16' },
    daylight: { name: 'Lumo Daylight', primary: 0x4338CA, secondary: 0x0284C7, bg: '#F6F8FE' },
    amoled:   { name: 'AMOLED Pitch',  primary: 0xA78BFA, secondary: 0x38BDF8, bg: '#000000' },
    mint:     { name: 'Obsidian Mint', primary: 0x4ADE80, secondary: 0x2DD4BF, bg: '#07110B' }
};

let activeThemeId = localStorage.getItem('lumo-m3-theme') || 'nocturne';
if (!LUMO_THEMES[activeThemeId]) activeThemeId = 'nocturne';

const sceneCallbacks = [];
function applyTheme(themeId) {
    if (!LUMO_THEMES[themeId]) return;
    activeThemeId = themeId;
    document.documentElement.setAttribute('data-theme', themeId);
    localStorage.setItem('lumo-m3-theme', themeId);
    const metaTheme = document.querySelector('meta[name="theme-color"]');
    if (metaTheme) metaTheme.setAttribute('content', LUMO_THEMES[themeId].bg);
    document.querySelectorAll('.swatch-btn[data-theme-id]').forEach((btn) => {
        btn.classList.toggle('active', btn.dataset.themeId === themeId);
    });
    sceneCallbacks.forEach((fn) => fn(LUMO_THEMES[themeId]));
}

applyTheme(activeThemeId);

document.querySelectorAll('.swatch-btn[data-theme-id]').forEach((btn) => {
    btn.addEventListener('click', () => applyTheme(btn.dataset.themeId));
});

// ==========================================
// 2. MOBILE NAVBAR DRAWER
// ==========================================
const hamburgerBtn = document.getElementById('hamburgerBtn');
const navLinksMenu = document.getElementById('navLinks');
if (hamburgerBtn && navLinksMenu) {
    hamburgerBtn.addEventListener('click', () => {
        hamburgerBtn.classList.toggle('active');
        navLinksMenu.classList.toggle('open');
    });
    navLinksMenu.querySelectorAll('a').forEach((link) => {
        link.addEventListener('click', () => {
            hamburgerBtn.classList.remove('active');
            navLinksMenu.classList.remove('open');
        });
    });
    document.addEventListener('click', (e) => {
        if (!hamburgerBtn.contains(e.target) && !navLinksMenu.contains(e.target)) {
            hamburgerBtn.classList.remove('active');
            navLinksMenu.classList.remove('open');
        }
    });
}

// ==========================================
// 3. THREE.JS BACKGROUND WAVE + INTERACTIVE 3D BENTO PRISM STAGE
// ==========================================
const reducedMotion = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;

// Scroll reading progress indicator
(() => {
    const progressEl = document.getElementById('scroll-progress');
    if (!progressEl) return;
    window.addEventListener('scroll', () => {
        const max = document.documentElement.scrollHeight - window.innerHeight;
        const pct = max > 0 ? Math.min(100, Math.max(0, (window.scrollY / max) * 100)) : 0;
        progressEl.style.width = `${pct.toFixed(1)}%`;
    }, { passive: true });
})();

if (typeof THREE !== 'undefined' && !reducedMotion) {
    // 3A. Full-viewport 3D Undulating Lattice Horizon + Starfield + Orbital Ring
    const bgCanvas = document.getElementById('webgl-canvas');
    if (bgCanvas) {
        const bgScene = new THREE.Scene();
        const bgCam = new THREE.PerspectiveCamera(64, window.innerWidth / window.innerHeight, 0.1, 100);
        bgCam.position.set(0, 0.6, 11);
        const bgRenderer = new THREE.WebGLRenderer({ canvas: bgCanvas, alpha: true, antialias: true });
        bgRenderer.setSize(window.innerWidth, window.innerHeight);
        bgRenderer.setPixelRatio(Math.min(window.devicePixelRatio, 1.75));

        const pCount = 1350;
        const positions = new Float32Array(pCount * 3);
        for (let i = 0; i < pCount; i++) {
            const radius = 3.2 + Math.random() * 15;
            const theta = Math.random() * Math.PI * 2;
            const y = (Math.random() - 0.5) * 20;
            positions[i * 3] = Math.cos(theta) * radius;
            positions[i * 3 + 1] = y;
            positions[i * 3 + 2] = Math.sin(theta) * radius - 3;
        }
        const pGeo = new THREE.BufferGeometry();
        pGeo.setAttribute('position', new THREE.BufferAttribute(positions, 3));
        const pMat = new THREE.PointsMaterial({
            size: 0.048,
            color: LUMO_THEMES[activeThemeId].secondary,
            transparent: true,
            opacity: 0.72
        });
        const points = new THREE.Points(pGeo, pMat);
        bgScene.add(points);

        // Undulating 3D wireframe terrain ribbon below viewport center
        const waveGeo = new THREE.PlaneGeometry(40, 22, 32, 18);
        const waveMat = new THREE.MeshBasicMaterial({
            color: LUMO_THEMES[activeThemeId].primary,
            wireframe: true,
            transparent: true,
            opacity: 0.13
        });
        const waveMesh = new THREE.Mesh(waveGeo, waveMat);
        waveMesh.rotation.x = -Math.PI / 2.25;
        waveMesh.position.set(0, -4.4, -4);
        bgScene.add(waveMesh);
        const wavePos = waveGeo.attributes.position;

        const torusGeo = new THREE.TorusGeometry(6.9, 0.02, 12, 96);
        const torusMat = new THREE.MeshBasicMaterial({
            color: LUMO_THEMES[activeThemeId].primary,
            transparent: true,
            opacity: 0.24
        });
        const orbitRing = new THREE.Mesh(torusGeo, torusMat);
        orbitRing.rotation.x = Math.PI / 2.55;
        bgScene.add(orbitRing);

        sceneCallbacks.push((spec) => {
            pMat.color.setHex(spec.secondary);
            torusMat.color.setHex(spec.primary);
            waveMat.color.setHex(spec.primary);
        });

        let mx = 0, my = 0;
        window.addEventListener('mousemove', (e) => {
            mx = (e.clientX / window.innerWidth - 0.5) * 1.5;
            my = (e.clientY / window.innerHeight - 0.5) * 1.5;
        });

        const clock = new THREE.Clock();
        function renderBg() {
            requestAnimationFrame(renderBg);
            const t = clock.getElapsedTime();
            const scrollFactor = Math.min(window.scrollY / 1600, 1);

            for (let i = 0; i < wavePos.count; i++) {
                const vx = wavePos.getX(i);
                const vy = wavePos.getY(i);
                const vz = Math.sin(vx * 0.36 + t * 0.9) * 0.42 + Math.cos(vy * 0.42 + t * 0.7) * 0.35;
                wavePos.setZ(i, vz);
            }
            wavePos.needsUpdate = true;

            points.rotation.y = t * 0.032 + scrollFactor * 0.6;
            orbitRing.rotation.z = t * 0.085;
            orbitRing.rotation.y = Math.sin(t * 0.35) * 0.18;
            bgCam.position.x += (mx - bgCam.position.x) * 0.045;
            bgCam.position.y += (0.55 - my - scrollFactor * 2.1 - bgCam.position.y) * 0.045;
            bgCam.lookAt(0, -scrollFactor * 1.1, 0);
            bgRenderer.render(bgScene, bgCam);
        }
        renderBg();

        window.addEventListener('resize', () => {
            bgCam.aspect = window.innerWidth / window.innerHeight;
            bgCam.updateProjectionMatrix();
            bgRenderer.setSize(window.innerWidth, window.innerHeight);
        });
    }

    // 3B. Hero Interactive 3D Bento Prism Cluster (Inertial Drag + Dual Rings + Satellites)
    const stageCanvas = document.getElementById('bento-3d-canvas');
    if (stageCanvas && stageCanvas.parentElement) {
        const container = stageCanvas.parentElement;
        const scene = new THREE.Scene();
        const camera = new THREE.PerspectiveCamera(44, container.clientWidth / container.clientHeight, 0.1, 100);
        camera.position.set(0, 0.15, 7.6);

        const renderer = new THREE.WebGLRenderer({ canvas: stageCanvas, alpha: true, antialias: true });
        renderer.setSize(container.clientWidth, container.clientHeight);
        renderer.setPixelRatio(Math.min(window.devicePixelRatio, 2));

        scene.add(new THREE.AmbientLight(0xffffff, 0.9));
        const keyLight = new THREE.PointLight(LUMO_THEMES[activeThemeId].primary, 2.8, 26);
        keyLight.position.set(4, 4, 6);
        scene.add(keyLight);
        const rimLight = new THREE.PointLight(LUMO_THEMES[activeThemeId].secondary, 2.5, 26);
        rimLight.position.set(-4, -3, 5);
        scene.add(rimLight);

        const cluster = new THREE.Group();
        scene.add(cluster);

        const cubeMat1 = new THREE.MeshPhysicalMaterial({
            color: LUMO_THEMES[activeThemeId].primary,
            roughness: 0.18,
            metalness: 0.22,
            transparent: true,
            opacity: 0.88
        });
        const cubeMat2 = new THREE.MeshPhysicalMaterial({
            color: LUMO_THEMES[activeThemeId].secondary,
            roughness: 0.20,
            metalness: 0.25,
            transparent: true,
            opacity: 0.84
        });
        const wireMat = new THREE.MeshBasicMaterial({
            color: 0xffffff,
            wireframe: true,
            transparent: true,
            opacity: 0.25
        });

        const boxGeo = new THREE.BoxGeometry(0.92, 0.92, 0.92);
        const innerCoreGeo = new THREE.IcosahedronGeometry(0.32, 0);
        const positions = [
            [-2.15, 1.38, -0.55],
            [2.1, 1.18, -0.4],
            [-2.0, -1.35, -0.5]
        ];
        const cubes = positions.map((pos, idx) => {
            const group = new THREE.Group();
            group.add(new THREE.Mesh(boxGeo, idx === 1 ? cubeMat2 : cubeMat1));
            group.add(new THREE.Mesh(new THREE.BoxGeometry(1.04, 1.04, 1.04), wireMat));
            group.add(new THREE.Mesh(innerCoreGeo, wireMat));
            group.position.set(pos[0], pos[1], pos[2]);
            cluster.add(group);
            return group;
        });

        const starGeo = new THREE.OctahedronGeometry(0.76, 0);
        starGeo.scale(1, 1.38, 0.74);
        const starMat = new THREE.MeshStandardMaterial({
            color: 0xffffff,
            emissive: LUMO_THEMES[activeThemeId].primary,
            emissiveIntensity: 0.55,
            roughness: 0.14
        });
        const starMesh = new THREE.Mesh(starGeo, starMat);
        starMesh.position.set(2.08, -1.28, -0.25);
        cluster.add(starMesh);

        const halo1 = new THREE.Mesh(
            new THREE.TorusGeometry(2.8, 0.028, 16, 90),
            new THREE.MeshBasicMaterial({ color: LUMO_THEMES[activeThemeId].secondary, transparent: true, opacity: 0.34 })
        );
        halo1.rotation.x = 1.15;
        halo1.rotation.y = 0.35;
        cluster.add(halo1);

        const halo2 = new THREE.Mesh(
            new THREE.TorusGeometry(3.2, 0.018, 14, 90),
            new THREE.MeshBasicMaterial({ color: LUMO_THEMES[activeThemeId].primary, transparent: true, opacity: 0.24 })
        );
        halo2.rotation.x = -0.85;
        halo2.rotation.y = -0.55;
        cluster.add(halo2);

        sceneCallbacks.push((spec) => {
            keyLight.color.setHex(spec.primary);
            rimLight.color.setHex(spec.secondary);
            cubeMat1.color.setHex(spec.primary);
            cubeMat2.color.setHex(spec.secondary);
            starMat.emissive.setHex(spec.primary);
            halo1.material.color.setHex(spec.secondary);
            halo2.material.color.setHex(spec.primary);
        });

        let targetRotX = 0.08, targetRotY = -0.14;
        let velX = 0, velY = 0;
        let dragging = false, lastX = 0, lastY = 0;
        const deviceCard = document.getElementById('hero-device-card');
        const satChips = container.querySelectorAll('.sat-chip');

        container.addEventListener('pointerdown', (e) => {
            if (e.target.closest && e.target.closest('.screen-pills')) return;
            dragging = true;
            lastX = e.clientX;
            lastY = e.clientY;
        });
        window.addEventListener('pointerup', () => { dragging = false; });
        container.addEventListener('pointermove', (e) => {
            const rect = container.getBoundingClientRect();
            const nx = (e.clientX - rect.left) / rect.width - 0.5;
            const ny = (e.clientY - rect.top) / rect.height - 0.5;
            if (dragging) {
                velY = (e.clientX - lastX) * 0.01;
                velX = (e.clientY - lastY) * 0.01;
                targetRotY += velY;
                targetRotX += velX;
                lastX = e.clientX;
                lastY = e.clientY;
            } else {
                targetRotY = nx * 0.62;
                targetRotX = ny * 0.38;
            }
            if (deviceCard) {
                deviceCard.style.transform = `translate(-50%, -50%) rotateY(${nx * 20}deg) rotateX(${-ny * 15}deg)`;
            }
            satChips.forEach((chip, idx) => {
                const factor = idx === 1 ? -14 : 14;
                chip.style.transform = `translate3d(${(nx * factor).toFixed(1)}px, ${(ny * factor).toFixed(1)}px, 0)`;
            });
        });

        const clock = new THREE.Clock();
        function renderBento() {
            requestAnimationFrame(renderBento);
            const t = clock.getElapsedTime();
            if (!dragging) {
                targetRotY += velY;
                targetRotX += velX;
                velX *= 0.92;
                velY *= 0.92;
            }
            cluster.rotation.y += (targetRotY + Math.sin(t * 0.5) * 0.07 - cluster.rotation.y) * 0.075;
            cluster.rotation.x += (targetRotX + Math.cos(t * 0.4) * 0.05 - cluster.rotation.x) * 0.075;
            cubes.forEach((c, i) => {
                c.rotation.x = t * (0.38 + i * 0.08);
                c.rotation.y = t * (0.44 - i * 0.07);
                c.position.y += Math.sin(t * 1.45 + i * 1.5) * 0.0028;
            });
            starMesh.rotation.y = t * 1.2;
            starMesh.rotation.z = Math.sin(t * 0.9) * 0.22;
            halo1.rotation.z = t * 0.18;
            halo2.rotation.z = -t * 0.14;
            renderer.render(scene, camera);
        }
        renderBento();

        const resizeStage = () => {
            if (!container.clientWidth || !container.clientHeight) return;
            camera.aspect = container.clientWidth / container.clientHeight;
            camera.updateProjectionMatrix();
            renderer.setSize(container.clientWidth, container.clientHeight);
        };
        window.addEventListener('resize', resizeStage);
    }
}

// Interactive Hero Device Screen Switcher
(() => {
    const pills = document.querySelectorAll('.screen-pill[data-src]');
    const img = document.getElementById('hero-screen-img');
    if (!pills.length || !img) return;
    pills.forEach((pill) => {
        pill.addEventListener('click', () => {
            pills.forEach((p) => p.classList.remove('active'));
            pill.classList.add('active');
            img.style.opacity = '0.35';
            setTimeout(() => {
                img.src = pill.dataset.src;
                img.style.opacity = '1';
            }, 130);
        });
    });
})();

// ==========================================
// 4. 3D TILT CARDS + CURSOR RADIAL GLOW
// ==========================================
function bindTiltCards(root = document) {
    if (reducedMotion) return;
    root.querySelectorAll('.tilt-card').forEach((card) => {
        if (card.dataset.tiltBound) return;
        card.dataset.tiltBound = '1';
        card.addEventListener('mousemove', (e) => {
            const rect = card.getBoundingClientRect();
            const x = e.clientX - rect.left;
            const y = e.clientY - rect.top;
            card.style.setProperty('--mouse-x', `${x}px`);
            card.style.setProperty('--mouse-y', `${y}px`);
            const rx = ((y / rect.height) - 0.5) * -7;
            const ry = ((x / rect.width) - 0.5) * 7;
            card.style.transform = `perspective(900px) rotateX(${rx.toFixed(2)}deg) rotateY(${ry.toFixed(2)}deg) translateY(-2px)`;
        });
        card.addEventListener('mouseleave', () => {
            card.style.transform = '';
        });
    });
}
bindTiltCards();

// ==========================================
// 5. LIVE RELEASE + LIVE CATALOG SEARCH & FILTER
// ==========================================
let catalogApps = [];
let mirrorMap = {};
let activeCategory = 'All';

function formatBytesCompact(bytes) {
    const n = Number(bytes || 0);
    if (!n || n <= 0) return '';
    const mb = n / (1024 * 1024);
    return mb >= 1 ? `${mb.toFixed(1)} MB` : `${Math.round(n / 1024)} KB`;
}

function formatDownloadsCompact(count) {
    const n = Number(count || 0);
    if (!n || n <= 0) return '';
    if (n >= 1000000) return `${(n / 1000000).toFixed(1)}M`;
    if (n >= 1000) return `${(n / 1000).toFixed(1)}K`;
    return String(n);
}

function lookupMirrorForApp(app) {
    if (!mirrorMap || typeof mirrorMap !== 'object') return null;
    const candidates = [
        (app.githubRepo || '').trim(),
        app.codebergRepo ? `cb:${app.codebergRepo.trim().replace(/^\/+|\/+$/g, '').toLowerCase()}` : '',
        app.gitlabRepo && app.id ? `gl:${app.gitlabRepo.trim().replace(/^\/+|\/+$/g, '').toLowerCase()}#${app.id}` : '',
        (app.id || '').trim()
    ].filter(Boolean);

    const keys = Object.keys(mirrorMap);
    for (const c of candidates) {
        if (mirrorMap[c]) return mirrorMap[c];
        const ci = keys.find((k) => k.toLowerCase() === c.toLowerCase());
        if (ci) return mirrorMap[ci];
    }
    return null;
}

function renderCatalog() {
    const grid = document.getElementById('live-catalog-grid');
    const searchInput = document.getElementById('catalog-search-input');
    if (!grid) return;

    const query = (searchInput ? searchInput.value : '').trim().toLowerCase();
    const filtered = catalogApps.filter((app) => {
        const catOk = activeCategory === 'All' || (app.category || 'Open Source') === activeCategory;
        const text = `${app.name || ''} ${app.description || ''} ${app.tagline || ''} ${app.author || ''} ${app.category || ''}`.toLowerCase();
        return catOk && (!query || text.includes(query));
    });

    if (filtered.length === 0) {
        grid.innerHTML = '<div class="catalog-skeleton glass">No matching open-source apps found. Try another filter!</div>';
        return;
    }

    grid.innerHTML = '';
    filtered.slice(0, 12).forEach((app) => {
        const card = document.createElement('a');
        card.className = 'catalog-card tilt-card';
        card.href = app.repoUrl || (app.githubRepo ? `https://github.com/${app.githubRepo}` : 'https://github.com/adityasaini404/lumo-store-apps');
        card.target = '_blank';
        card.rel = 'noopener';

        const iconUrl = (app.icon || '').trim();
        const initial = (app.name || 'L').trim().charAt(0).toUpperCase();
        if (iconUrl) {
            const img = document.createElement('img');
            img.className = 'catalog-app-icon';
            img.src = iconUrl;
            img.alt = app.name || 'App';
            img.loading = 'lazy';
            img.onerror = () => {
                const fallback = document.createElement('div');
                fallback.className = 'catalog-app-icon';
                fallback.textContent = initial;
                img.replaceWith(fallback);
            };
            card.appendChild(img);
        } else {
            const fallback = document.createElement('div');
            fallback.className = 'catalog-app-icon';
            fallback.textContent = initial;
            card.appendChild(fallback);
        }

        const meta = document.createElement('div');
        meta.className = 'catalog-meta';
        const title = document.createElement('h4');
        title.textContent = app.name || 'App';
        const desc = document.createElement('p');
        desc.textContent = app.tagline || app.description || 'Open-source Android release';
        const tagRow = document.createElement('div');
        tagRow.className = 'catalog-tag-row';

        const tag = document.createElement('span');
        tag.className = 'catalog-tag';
        tag.textContent = app.category || 'Open Source';
        tagRow.appendChild(tag);

        const mir = lookupMirrorForApp(app);
        if (mir && mir.version) {
            const ver = document.createElement('span');
            ver.className = 'catalog-ver';
            ver.textContent = mir.version;
            tagRow.appendChild(ver);
        }
        const szText = mir ? formatBytesCompact(mir.size) : '';
        if (szText) {
            const sz = document.createElement('span');
            sz.className = 'catalog-stat';
            sz.textContent = `· ${szText}`;
            tagRow.appendChild(sz);
        }
        const dlText = mir ? formatDownloadsCompact(mir.downloadCount) : '';
        if (dlText) {
            const dl = document.createElement('span');
            dl.className = 'catalog-stat';
            dl.textContent = `· ${dlText} ↓`;
            tagRow.appendChild(dl);
        }

        meta.appendChild(title);
        meta.appendChild(desc);
        meta.appendChild(tagRow);
        card.appendChild(meta);
        grid.appendChild(card);
    });
    bindTiltCards(grid);
}

document.addEventListener('DOMContentLoaded', () => {
    const verEl = document.getElementById('app-version');
    const dlTop = document.getElementById('download-btn');
    const dlTopLabel = document.getElementById('download-btn-label');
    const dlBottom = document.getElementById('download-btn-bottom');
    const dlVerPill = document.getElementById('dl-ver-pill');
    const heroApkSize = document.getElementById('hero-apk-size');
    const releaseNotesLink = document.getElementById('release-notes-link');

    fetch('https://api.github.com/repos/adityasaini404/LumoStore/releases/latest')
        .then((r) => (r.ok ? r.json() : null))
        .then((data) => {
            if (!data) return;
            if (data.tag_name) {
                if (verEl) verEl.innerText = `${data.tag_name} · Signed Live Release`;
                if (dlTopLabel) dlTopLabel.innerText = `Download ${data.tag_name} APK`;
                if (dlVerPill) dlVerPill.innerText = data.tag_name;
                if (releaseNotesLink && data.html_url) releaseNotesLink.href = data.html_url;
            }
            const apkAsset = (data.assets || []).find((a) => a.name && a.name.toLowerCase().endsWith('.apk'));
            if (apkAsset && apkAsset.browser_download_url) {
                if (dlTop) dlTop.href = apkAsset.browser_download_url;
                if (dlBottom) dlBottom.href = apkAsset.browser_download_url;
                if (heroApkSize && apkAsset.size) {
                    heroApkSize.innerText = `${(apkAsset.size / (1024 * 1024)).toFixed(1)} MB`;
                }
            }
        })
        .catch(() => {
            if (verEl) verEl.innerText = 'v2.0.0 · Open Source Release';
        });

    Promise.all([
        fetch('https://raw.githubusercontent.com/adityasaini404/lumo-store-apps/main/apps.json').then((r) => (r.ok ? r.json() : [])).catch(() => []),
        fetch('https://raw.githubusercontent.com/adityasaini404/lumo-store-apps/main/mirror.json').then((r) => (r.ok ? r.json() : {})).catch(() => ({}))
    ]).then(([apps, mirror]) => {
        catalogApps = Array.isArray(apps) ? apps : [];
        mirrorMap = mirror && typeof mirror === 'object' ? mirror : {};

        const countEl = document.getElementById('catalog-count');
        const labelEl = document.getElementById('catalog-label');
        if (countEl && labelEl && catalogApps.length > 0) {
            countEl.innerText = `${catalogApps.length}+`;
            labelEl.innerText = 'Catalog Apps';
        }

        const mirrorSummaryEl = document.getElementById('catalog-mirror-summary');
        const heroMirrorDl = document.getElementById('hero-mirror-dl');
        const entries = Object.values(mirrorMap || {});
        const totalDls = entries.reduce((acc, e) => acc + Number((e && e.downloadCount) || 0), 0);
        if (heroMirrorDl && totalDls > 0) {
            heroMirrorDl.textContent = `${formatDownloadsCompact(totalDls)}+ DLs`;
        }
        if (mirrorSummaryEl) {
            if (entries.length > 0) {
                mirrorSummaryEl.textContent = `${entries.length} synced · ${formatDownloadsCompact(totalDls) || '0'} total downloads`;
            } else {
                mirrorSummaryEl.textContent = `${catalogApps.length} catalog apps`;
            }
        }

        const filterBar = document.getElementById('catalog-filters');
        if (filterBar && catalogApps.length > 0) {
            const cats = ['All', ...new Set(catalogApps.map((a) => a.category || 'Open Source').filter(Boolean))].slice(0, 7);
            filterBar.innerHTML = '';
            cats.forEach((cat) => {
                const btn = document.createElement('button');
                btn.className = `filter-pill ${cat === 'All' ? 'active' : ''}`;
                btn.textContent = cat;
                btn.addEventListener('click', () => {
                    activeCategory = cat;
                    filterBar.querySelectorAll('.filter-pill').forEach((b) => b.classList.toggle('active', b === btn));
                    renderCatalog();
                });
                filterBar.appendChild(btn);
            });
        }
        renderCatalog();
    });

    const searchInput = document.getElementById('catalog-search-input');
    if (searchInput) searchInput.addEventListener('input', renderCatalog);
});

// ==========================================
// 6. DEVELOPER REPO PLAYGROUND (LIVE ANALYZER)
// ==========================================
(() => {
    const inputEl = document.getElementById('pg-repo-input');
    const runBtn = document.getElementById('pg-analyze-btn');
    const presets = document.querySelectorAll('.pg-chip[data-repo]');
    const statusPill = document.getElementById('pg-status-pill');
    const terminalEl = document.getElementById('pg-terminal');
    const iconEl = document.getElementById('pg-app-icon');
    const nameEl = document.getElementById('pg-app-name');
    const authorEl = document.getElementById('pg-app-author');
    const verEl = document.getElementById('pg-app-ver');
    const apkBadgeEl = document.getElementById('pg-apk-badge');
    const descEl = document.getElementById('pg-app-desc');
    const starsEl = document.getElementById('pg-stars');
    const sizeEl = document.getElementById('pg-size');
    const jsonOut = document.getElementById('pg-json-output');
    const copyJsonBtn = document.getElementById('pg-copy-json');
    const openIssueBtn = document.getElementById('pg-open-issue');

    if (!inputEl || !runBtn || !jsonOut) return;

    function logTerm(tag, cls, msg) {
        if (!terminalEl) return;
        const line = document.createElement('div');
        line.className = 'term-line';
        const span = document.createElement('span');
        span.className = cls;
        span.textContent = tag;
        line.appendChild(span);
        line.appendChild(document.createTextNode(' ' + msg));
        terminalEl.appendChild(line);
        terminalEl.scrollTop = terminalEl.scrollHeight;
    }

    function parseRepoSlug(raw) {
        const cleaned = (raw || '').trim()
            .replace(/^https?:\/\/(www\.)?github\.com\//i, '')
            .replace(/\/(releases|tree|blob|issues).*$/i, '')
            .replace(/\.git$/i, '')
            .replace(/^\/+|\/+$/g, '');
        const parts = cleaned.split('/').filter(Boolean);
        return parts.length >= 2 ? `${parts[0]}/${parts[1]}` : '';
    }

    async function analyzeRepo() {
        const slug = parseRepoSlug(inputEl.value);
        if (!slug) {
            if (statusPill) statusPill.textContent = 'Invalid URL';
            if (terminalEl) terminalEl.innerHTML = '';
            logTerm('[err]', 't-warn', 'Enter owner/repo or https://github.com/owner/repo');
            return;
        }

        if (terminalEl) terminalEl.innerHTML = '';
        if (statusPill) statusPill.textContent = 'Fetching...';
        logTerm('[forge]', 't-info', `Querying GitHub API for ${slug}...`);

        let repoData = null;
        let relList = [];
        let rootEntries = [];
        try {
            const [rRes, relRes, cntRes] = await Promise.all([
                fetch(`https://api.github.com/repos/${slug}`),
                fetch(`https://api.github.com/repos/${slug}/releases?per_page=15`),
                fetch(`https://api.github.com/repos/${slug}/contents`)
            ]);
            if (rRes.ok) repoData = await rRes.json();
            if (relRes.ok) {
                const parsedRels = await relRes.json();
                if (Array.isArray(parsedRels)) relList = parsedRels.filter((r) => !r.draft);
            }
            if (cntRes.ok) {
                const parsed = await cntRes.json();
                if (Array.isArray(parsed)) rootEntries = parsed;
            }
        } catch (_) {}

        const owner = slug.split('/')[0];
        const repoName = slug.split('/')[1];
        const displayName = repoName.replace(/[-_]+/g, ' ').replace(/\b\w/g, (c) => c.toUpperCase());
        const desc = (repoData && repoData.description) || `${displayName} open-source Android release`;
        const stars = repoData && typeof repoData.stargazers_count === 'number' ? repoData.stargazers_count.toLocaleString() : 'Open Source';
        const isPkg = (n) => /\.(apk|apks|xapk|apkm)$/i.test(n || '');
        const totalDls = relList.reduce(
            (sum, rel) => sum + (rel.assets || []).filter((a) => isPkg(a.name)).reduce((s, a) => s + Number(a.download_count || 0), 0),
            0
        );
        const relData = relList.find((r) => !r.prerelease && (r.assets || []).some((a) => isPkg(a.name)))
            || relList.find((r) => (r.assets || []).some((a) => isPkg(a.name)))
            || relList[0]
            || null;
        const tag = (relData && relData.tag_name) || 'latest';
        const apkAsset = relData && (relData.assets || []).find((a) => isPkg(a.name));
        const apkMb = apkAsset && apkAsset.size ? `${(apkAsset.size / (1024 * 1024)).toFixed(1)} MB` : 'Release APK';
        const cat = (repoData && Array.isArray(repoData.topics) && repoData.topics.find((t) => /tool|media|game|dev|util/i.test(t))) || 'Utility';
        const logoFile = rootEntries.find((f) => f && f.type === 'file' && /^(logo|icon|app_icon|ic_launcher)\.(png|webp)$/i.test(f.name));
        const candidateIcon = slug.toLowerCase() === 'adityasaini404/lumostore'
            ? 'https://adityasaini404.github.io/LumoStore/assets/ic_lumo_logo.png'
            : (logoFile && logoFile.download_url) || '';

        if (nameEl) nameEl.textContent = displayName;
        if (authorEl) authorEl.textContent = `by ${owner} · ${cat}`;
        if (verEl) verEl.textContent = tag;
        if (apkBadgeEl) apkBadgeEl.textContent = apkAsset ? apkAsset.name : 'Release Target';
        if (descEl) descEl.textContent = desc;
        if (starsEl) starsEl.textContent = stars;
        if (sizeEl) sizeEl.textContent = totalDls > 0 ? `${apkMb} · ${totalDls.toLocaleString()} ↓` : apkMb;
        if (iconEl) {
            iconEl.onerror = () => { iconEl.src = 'assets/ic_lumo_logo.png'; };
            iconEl.src = slug.toLowerCase() === 'adityasaini404/lumostore'
                ? 'assets/ic_lumo_logo.png'
                : (candidateIcon || 'assets/ic_lumo_logo.png');
        }

        const entry = {
            name: displayName,
            id: repoName.toLowerCase().replace(/[^a-z0-9]/g, ''),
            description: desc,
            icon: candidateIcon,
            repoUrl: `https://github.com/${slug}`,
            githubRepo: slug,
            category: cat.charAt(0).toUpperCase() + cat.slice(1),
            author: owner,
            screenshots: []
        };
        const pretty = JSON.stringify(entry, null, 2);
        jsonOut.textContent = pretty;

        if (openIssueBtn) {
            const title = encodeURIComponent(`App Submission: ${displayName}`);
            const issueBody = encodeURIComponent(
                `### App Submission (${displayName})\n\n| Field | Value |\n|---|---|\n| **Repository** | \`${slug}\` |\n| **Latest Release** | \`${tag}\` |\n\n### Ready for \`apps.json\`\n\n\`\`\`json\n${pretty}\n\`\`\`\n`
            );
            openIssueBtn.href = `https://github.com/adityasaini404/lumo-store-apps/issues/new?title=${title}&body=${issueBody}`;
        }

        if (repoData) {
            logTerm('[ok]', 't-ok', `Repo verified (${stars} stars)`);
            logTerm('[release]', 't-info', `${tag} · ${apkAsset ? `${apkAsset.name} (${apkMb})` : 'No direct .apk in latest tag'}`);
            logTerm('[mirror]', 't-info', `Lifetime APK downloads across ${relList.length} releases: ${totalDls.toLocaleString()}`);
            logTerm('[schema]', 't-ok', 'Ready-to-merge apps.json object generated.');
            if (statusPill) statusPill.textContent = 'Synced ✓';
        } else {
            logTerm('[fallback]', 't-warn', 'GitHub API offline/rate-limited; built schema offline from repo slug.');
            if (statusPill) statusPill.textContent = 'Offline Schema';
        }
    }

    runBtn.addEventListener('click', analyzeRepo);
    inputEl.addEventListener('keydown', (e) => { if (e.key === 'Enter') analyzeRepo(); });
    presets.forEach((chip) => {
        chip.addEventListener('click', () => {
            inputEl.value = `https://github.com/${chip.dataset.repo}`;
            analyzeRepo();
        });
    });

    if (copyJsonBtn) {
        copyJsonBtn.addEventListener('click', async () => {
            await navigator.clipboard.writeText(jsonOut.textContent || '{}');
            copyJsonBtn.textContent = 'Copied ✓';
            setTimeout(() => { copyJsonBtn.textContent = 'Copy JSON'; }, 1600);
        });
    }

    analyzeRepo();
})();

// ==========================================
// 7. SCROLL REVEAL, DRAG SLIDER & LIGHTBOX
// ==========================================
const revealObserver = new IntersectionObserver((entries, observer) => {
    entries.forEach((entry) => {
        if (entry.isIntersecting) {
            entry.target.classList.add('active');
            observer.unobserve(entry.target);
        }
    });
}, { threshold: 0.1 });
document.querySelectorAll('.reveal').forEach((el) => revealObserver.observe(el));

(() => {
    const slider = document.getElementById('sliderTrack');
    const cards = Array.from(document.querySelectorAll('.phone-card'));
    const modal = document.getElementById('lightbox-modal');
    const lbImg = document.getElementById('lightbox-img');
    const lbCap = document.getElementById('lightbox-caption');
    const closeBtn = document.getElementById('lightbox-close');
    const prevBtn = document.getElementById('lightbox-prev');
    const nextBtn = document.getElementById('lightbox-next');

    if (slider) {
        let isDown = false, moved = false, startX = 0, scrollLeft = 0;
        slider.addEventListener('mousedown', (e) => {
            isDown = true; moved = false;
            startX = e.pageX - slider.offsetLeft;
            scrollLeft = slider.scrollLeft;
        });
        window.addEventListener('mouseup', () => { isDown = false; });
        slider.addEventListener('mousemove', (e) => {
            if (!isDown) return;
            const dx = e.pageX - slider.offsetLeft - startX;
            if (Math.abs(dx) > 6) moved = true;
            slider.scrollLeft = scrollLeft - dx * 1.6;
        });

        let currentIndex = 0;
        function showLightbox(idx) {
            if (!cards.length || !modal || !lbImg) return;
            currentIndex = (idx + cards.length) % cards.length;
            const c = cards[currentIndex];
            lbImg.src = c.dataset.src || '';
            if (lbCap) lbCap.textContent = c.dataset.caption || '';
            modal.classList.add('open');
            modal.setAttribute('aria-hidden', 'false');
        }
        function closeLightbox() {
            if (!modal) return;
            modal.classList.remove('open');
            modal.setAttribute('aria-hidden', 'true');
        }

        cards.forEach((c, idx) => {
            c.addEventListener('click', () => {
                if (moved) return;
                showLightbox(idx);
            });
        });
        if (closeBtn) closeBtn.addEventListener('click', closeLightbox);
        if (prevBtn) prevBtn.addEventListener('click', () => showLightbox(currentIndex - 1));
        if (nextBtn) nextBtn.addEventListener('click', () => showLightbox(currentIndex + 1));
        if (modal) {
            modal.addEventListener('click', (e) => { if (e.target === modal) closeLightbox(); });
            window.addEventListener('keydown', (e) => {
                if (!modal.classList.contains('open')) return;
                if (e.key === 'Escape') closeLightbox();
                if (e.key === 'ArrowLeft') showLightbox(currentIndex - 1);
                if (e.key === 'ArrowRight') showLightbox(currentIndex + 1);
            });
        }
    }
})();

// ==========================================
// 8. DEVELOPER BADGE STUDIO
// ==========================================
(() => {
    const urlInput = document.getElementById('badge-repo-url');
    const previewImg = document.getElementById('badge-preview-img');
    const previewLink = document.getElementById('badge-preview-link');
    const snippetEl = document.getElementById('badge-snippet');
    const stylePills = document.querySelectorAll('.style-pill[data-style]');
    const formatToggle = document.getElementById('badge-format-toggle');
    const copyMdBtn = document.getElementById('copy-markdown-btn');
    const copyHtmlBtn = document.getElementById('copy-html-btn');
    if (!urlInput || !previewImg || !snippetEl) return;

    const files = {
        dark: { svg: 'get-it-on-lumo-store.svg', png: 'get-it-on-lumo-store.png', alt: 'Get it on Lumo Store', h: 68 },
        light: { svg: 'get-it-on-lumo-store-light.svg', png: 'get-it-on-lumo-store-light.png', alt: 'Get it on Lumo Store', h: 68 },
        compact: { svg: 'available-on-lumo-store.svg', png: 'available-on-lumo-store.png', alt: 'Available on Lumo Store', h: 44 }
    };
    const baseHosted = 'https://adityasaini404.github.io/LumoStore/badges';
    let currentStyle = 'dark';
    let currentFormat = 'svg';

    function updateBadgeStudio() {
        const target = (urlInput.value || '').trim() || 'https://adityasaini404.github.io/LumoStore/';
        const spec = files[currentStyle] || files.dark;
        const fileName = currentFormat === 'png' ? spec.png : spec.svg;
        previewImg.src = `badges/${fileName}`;
        previewImg.alt = spec.alt;
        previewLink.href = target;
        snippetEl.textContent = `[![${spec.alt}](${baseHosted}/${fileName})](${target})`;
    }

    stylePills.forEach((btn) => {
        btn.addEventListener('click', () => {
            stylePills.forEach((b) => b.classList.remove('active'));
            btn.classList.add('active');
            currentStyle = btn.dataset.style || 'dark';
            updateBadgeStudio();
        });
    });

    if (formatToggle) {
        formatToggle.addEventListener('click', () => {
            currentFormat = currentFormat === 'svg' ? 'png' : 'svg';
            formatToggle.textContent = `Format: ${currentFormat.toUpperCase()}`;
            updateBadgeStudio();
        });
    }

    urlInput.addEventListener('input', updateBadgeStudio);
    if (copyMdBtn) {
        copyMdBtn.addEventListener('click', async () => {
            await navigator.clipboard.writeText(snippetEl.textContent || '');
            copyMdBtn.innerHTML = '<span class="material-symbols-outlined">check</span> Copied Markdown!';
            setTimeout(() => { copyMdBtn.innerHTML = '<span class="material-symbols-outlined">content_copy</span> Copy Markdown'; }, 1800);
        });
    }
    if (copyHtmlBtn) {
        copyHtmlBtn.addEventListener('click', async () => {
            const target = (urlInput.value || '').trim() || 'https://adityasaini404.github.io/LumoStore/';
            const spec = files[currentStyle] || files.dark;
            const fileName = currentFormat === 'png' ? spec.png : spec.svg;
            const html = `<a href="${target}">\n  <img src="${baseHosted}/${fileName}" alt="${spec.alt}" height="${spec.h}" />\n</a>`;
            await navigator.clipboard.writeText(html);
            copyHtmlBtn.innerHTML = '<span class="material-symbols-outlined">check</span> Copied HTML!';
            setTimeout(() => { copyHtmlBtn.innerHTML = '<span class="material-symbols-outlined">code</span> Copy HTML'; }, 1800);
        });
    }
    updateBadgeStudio();
})();

// ==========================================
// 9. CREATOR UPI SUPPORT & CHECKSUM COPY
// ==========================================
(() => {
    const amountPills = document.querySelectorAll('.amount-pill[data-amount]');
    const upiPayLink = document.getElementById('upi-pay-link');
    const copyUpiBtn = document.getElementById('copy-upi-btn');
    const copyShaBtn = document.getElementById('copy-sha-btn');
    const shaEl = document.getElementById('apk-sha256');
    const upiId = 'adityasaini404@ptaxis';

    amountPills.forEach((pill) => {
        pill.addEventListener('click', () => {
            amountPills.forEach((p) => p.classList.remove('active'));
            pill.classList.add('active');
            const amt = pill.dataset.amount || '49';
            if (upiPayLink) {
                upiPayLink.href = `upi://pay?pa=${encodeURIComponent(upiId)}&pn=${encodeURIComponent('Aditya Saini')}&cu=INR&tn=${encodeURIComponent('Support Lumo Store')}&am=${amt}`;
                upiPayLink.innerHTML = `<span class="material-symbols-outlined">qr_code_2</span> Pay ₹${amt} via UPI App`;
            }
        });
    });

    if (copyUpiBtn) {
        copyUpiBtn.addEventListener('click', async () => {
            await navigator.clipboard.writeText(upiId);
            copyUpiBtn.textContent = 'Copied ✓';
            setTimeout(() => { copyUpiBtn.textContent = 'Copy UPI ID'; }, 1600);
        });
    }
    if (copyShaBtn && shaEl) {
        copyShaBtn.addEventListener('click', async () => {
            await navigator.clipboard.writeText((shaEl.textContent || '').trim());
            copyShaBtn.textContent = 'Copied ✓';
            setTimeout(() => { copyShaBtn.textContent = 'Copy'; }, 1600);
        });
    }
})();

// ==========================================
// 10. DEVELOPER COMMAND PALETTE (CTRL+K / CMD+K)
// ==========================================
(() => {
    const modal = document.getElementById('cmd-modal');
    const input = document.getElementById('cmd-input');
    const list = document.getElementById('cmd-list');
    const trigger = document.getElementById('cmd-trigger');
    if (!modal || !input || !list) return;

    const actions = [
        { label: 'Jump to Developer Repo Playground', cat: 'Navigation', icon: 'terminal', run: () => { location.hash = '#playground'; } },
        { label: 'Browse Live App Catalog', cat: 'Navigation', icon: 'apps', run: () => { location.hash = '#catalog'; } },
        { label: 'Open Developer Badge Studio', cat: 'Navigation', icon: 'verified', run: () => { location.hash = '#badges'; } },
        { label: 'Download Signed APK (v2.0.0)', cat: 'Release', icon: 'download', run: () => { location.hash = '#download'; } },
        { label: 'Switch Theme: Lumo Nocturne', cat: 'Theme', icon: 'dark_mode', run: () => applyTheme('nocturne') },
        { label: 'Switch Theme: Lumo Daylight', cat: 'Theme', icon: 'light_mode', run: () => applyTheme('daylight') },
        { label: 'Switch Theme: AMOLED Pitch', cat: 'Theme', icon: 'contrast', run: () => applyTheme('amoled') },
        { label: 'Switch Theme: Obsidian Mint', cat: 'Theme', icon: 'eco', run: () => applyTheme('mint') },
        { label: 'Copy Creator UPI ID (adityasaini404@ptaxis)', cat: 'Support', icon: 'favorite', run: () => navigator.clipboard.writeText('adityasaini404@ptaxis') },
        { label: 'Open GitHub Releases', cat: 'External', icon: 'open_in_new', run: () => window.open('https://github.com/adityasaini404/LumoStore/releases', '_blank', 'noopener') }
    ];

    function renderList(q = '') {
        const needle = q.trim().toLowerCase();
        list.innerHTML = '';
        actions.filter((a) => !needle || a.label.toLowerCase().includes(needle) || a.cat.toLowerCase().includes(needle)).forEach((a) => {
            const btn = document.createElement('button');
            btn.className = 'cmd-item';
            btn.innerHTML = `<span class="cmd-item-left"><span class="material-symbols-outlined">${a.icon}</span><span>${a.label}</span></span><span class="cmd-cat">${a.cat}</span>`;
            btn.addEventListener('click', () => { a.run(); closeCmd(); });
            list.appendChild(btn);
        });
    }

    function openCmd() {
        modal.classList.add('open');
        modal.setAttribute('aria-hidden', 'false');
        input.value = '';
        renderList();
        setTimeout(() => input.focus(), 20);
    }
    function closeCmd() {
        modal.classList.remove('open');
        modal.setAttribute('aria-hidden', 'true');
    }

    if (trigger) trigger.addEventListener('click', openCmd);
    input.addEventListener('input', () => renderList(input.value));
    modal.addEventListener('click', (e) => { if (e.target === modal) closeCmd(); });
    window.addEventListener('keydown', (e) => {
        if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
            e.preventDefault();
            if (modal.classList.contains('open')) closeCmd(); else openCmd();
        } else if (e.key === 'Escape' && modal.classList.contains('open')) {
            closeCmd();
        }
    });
})();

const yearEl = document.getElementById('year');
if (yearEl) yearEl.innerText = new Date().getFullYear();
