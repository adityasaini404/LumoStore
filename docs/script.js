// ==========================================
// 1. THEME TOGGLE (Default: DARK)
// ==========================================
const themeToggleBtn = document.getElementById('theme-toggle');
const themeIcon = document.getElementById('theme-icon');
const htmlElement = document.documentElement;

const savedTheme = localStorage.getItem('lumo-theme-v2') || 'dark';
htmlElement.setAttribute('data-theme', savedTheme);
if (themeIcon) themeIcon.innerText = savedTheme === 'dark' ? 'light_mode' : 'dark_mode';

if (themeToggleBtn) {
    themeToggleBtn.addEventListener('click', () => {
        const currentTheme = htmlElement.getAttribute('data-theme');
        const newTheme = currentTheme === 'dark' ? 'light' : 'dark';
        htmlElement.setAttribute('data-theme', newTheme);
        localStorage.setItem('lumo-theme-v2', newTheme);
        if (themeIcon) themeIcon.innerText = newTheme === 'dark' ? 'light_mode' : 'dark_mode';
    });
}

// ==========================================
// 2. HAMBURGER MENU (Mobile)
// ==========================================
const hamburgerBtn = document.getElementById('hamburgerBtn');
const navLinksMenu = document.getElementById('navLinks');

if (hamburgerBtn && navLinksMenu) {
    hamburgerBtn.addEventListener('click', () => {
        hamburgerBtn.classList.toggle('active');
        navLinksMenu.classList.toggle('open');
    });

    navLinksMenu.querySelectorAll('a').forEach(link => {
        link.addEventListener('click', () => {
            hamburgerBtn.classList.remove('active');
            navLinksMenu.classList.remove('open');
        });
    });

    document.addEventListener('click', (e) => {
        if (!hamburgerBtn.contains(e.target) &&
            !navLinksMenu.contains(e.target) &&
            navLinksMenu.classList.contains('open')) {
            hamburgerBtn.classList.remove('active');
            navLinksMenu.classList.remove('open');
        }
    });
}

// ==========================================
// 3. LIVE RELEASE & CATALOG HYDRATION
// ==========================================
document.addEventListener('DOMContentLoaded', () => {
    const verEl = document.getElementById('app-version');
    const dlTop = document.getElementById('download-btn');
    const dlBottom = document.getElementById('download-btn-bottom');

    fetch('https://api.github.com/repos/adityasaini404/LumoStore/releases/latest')
        .then(r => (r.ok ? r.json() : null))
        .then(data => {
            if (!data) return;
            if (data.tag_name && verEl) {
                verEl.innerText = `${data.tag_name} · Now available`;
            }
            const apkAsset = (data.assets || []).find(a => a.name && a.name.toLowerCase().endsWith('.apk'));
            if (apkAsset && apkAsset.browser_download_url) {
                if (dlTop) dlTop.href = apkAsset.browser_download_url;
                if (dlBottom) dlBottom.href = apkAsset.browser_download_url;
            }
        })
        .catch(() => {
            if (verEl) verEl.innerText = 'v4.0.0 · Open Source Release';
        });

    const catalogGrid = document.getElementById('live-catalog-grid');
    const catalogCountEl = document.getElementById('catalog-count');
    const catalogLabelEl = document.getElementById('catalog-label');

    fetch('https://raw.githubusercontent.com/adityasaini404/lumo-store-apps/main/apps.json')
        .then(r => (r.ok ? r.json() : []))
        .then(apps => {
            if (!Array.isArray(apps) || apps.length === 0) {
                if (catalogGrid) {
                    catalogGrid.innerHTML = '<div class="catalog-skeleton glass">Browse open-source Android apps inside the Lumo Store client.</div>';
                }
                return;
            }
            if (catalogCountEl && catalogLabelEl) {
                catalogCountEl.innerText = `${apps.length}+`;
                catalogLabelEl.innerText = 'Catalog Apps';
            }
            if (catalogGrid) {
                catalogGrid.innerHTML = '';
                apps.slice(0, 8).forEach(app => {
                    const card = document.createElement('a');
                    card.className = 'catalog-card interactive';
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
                    const tag = document.createElement('span');
                    tag.className = 'catalog-tag';
                    tag.textContent = app.category || 'Open Source';

                    meta.appendChild(title);
                    meta.appendChild(desc);
                    meta.appendChild(tag);
                    card.appendChild(meta);
                    catalogGrid.appendChild(card);
                });
            }
        })
        .catch(() => {
            if (catalogGrid) {
                catalogGrid.innerHTML = '<div class="catalog-skeleton glass">Explore open-source apps directly inside Lumo Store.</div>';
            }
        });
});

// ==========================================
// 4. THREE.JS 3D BACKGROUND
// ==========================================
const canvas = document.getElementById('webgl-canvas');
if (canvas && typeof THREE !== 'undefined') {
    const scene = new THREE.Scene();
    const camera = new THREE.PerspectiveCamera(75, window.innerWidth / window.innerHeight, 0.1, 1000);
    const renderer = new THREE.WebGLRenderer({ canvas, alpha: true, antialias: true });

    renderer.setSize(window.innerWidth, window.innerHeight);
    renderer.setPixelRatio(Math.min(window.devicePixelRatio, 2));

    const geometry = new THREE.IcosahedronGeometry(3, 1);
    const material = new THREE.MeshBasicMaterial({
        color: 0x7476FC,
        wireframe: true,
        transparent: true,
        opacity: 0.16
    });
    const icosahedron = new THREE.Mesh(geometry, material);
    scene.add(icosahedron);

    const particlesGeometry = new THREE.BufferGeometry();
    const particlesCount = 1600;
    const posArray = new Float32Array(particlesCount * 3);
    for (let i = 0; i < particlesCount * 3; i++) {
        posArray[i] = (Math.random() - 0.5) * 30;
    }
    particlesGeometry.setAttribute('position', new THREE.BufferAttribute(posArray, 3));
    const particlesMaterial = new THREE.PointsMaterial({
        size: 0.032,
        color: 0x38BDF8,
        transparent: true,
        opacity: 0.75,
        blending: THREE.AdditiveBlending
    });
    const particles = new THREE.Points(particlesGeometry, particlesMaterial);
    scene.add(particles);

    camera.position.z = 7;

    let mouseX = 0, mouseY = 0;
    document.addEventListener('mousemove', (e) => {
        mouseX = e.clientX / window.innerWidth - 0.5;
        mouseY = e.clientY / window.innerHeight - 0.5;
    });

    const clock = new THREE.Clock();
    function animate() {
        requestAnimationFrame(animate);
        const t = clock.getElapsedTime();
        icosahedron.rotation.y = t * 0.1;
        icosahedron.rotation.x = t * 0.05;
        particles.rotation.y = t * 0.04;
        camera.position.x += (mouseX * 2 - camera.position.x) * 0.05;
        camera.position.y += (-mouseY * 2 - camera.position.y) * 0.05;
        camera.lookAt(scene.position);
        renderer.render(scene, camera);
    }
    animate();

    window.addEventListener('resize', () => {
        camera.aspect = window.innerWidth / window.innerHeight;
        camera.updateProjectionMatrix();
        renderer.setSize(window.innerWidth, window.innerHeight);
    });
}

// ==========================================
// 5. CUSTOM CURSOR
// ==========================================
const cursorDot = document.querySelector('.cursor-dot');
const cursorOutline = document.querySelector('.cursor-outline');
if (cursorDot && cursorOutline) {
    window.addEventListener('mousemove', (e) => {
        cursorDot.style.left = `${e.clientX}px`;
        cursorDot.style.top = `${e.clientY}px`;
        cursorOutline.animate({ left: `${e.clientX}px`, top: `${e.clientY}px` }, { duration: 450, fill: 'forwards' });
    });

    document.addEventListener('mouseover', (e) => {
        if (e.target && e.target.closest && e.target.closest('.interactive')) {
            cursorOutline.classList.add('hover');
        } else {
            cursorOutline.classList.remove('hover');
        }
    });
}

// ==========================================
// 6. SCROLL REVEAL & BENTO GLOW
// ==========================================
const revealElements = document.querySelectorAll('.reveal');
const revealObserver = new IntersectionObserver((entries, observer) => {
    entries.forEach(entry => {
        if (entry.isIntersecting) {
            entry.target.classList.add('active');
            observer.unobserve(entry.target);
        }
    });
}, { threshold: 0.12 });
revealElements.forEach(el => revealObserver.observe(el));

document.querySelectorAll('.bento-card').forEach(card => {
    card.addEventListener('mousemove', (e) => {
        const rect = card.getBoundingClientRect();
        card.style.setProperty('--mouse-x', `${e.clientX - rect.left}px`);
        card.style.setProperty('--mouse-y', `${e.clientY - rect.top}px`);
    });
});

// ==========================================
// 7. DRAG TO SCROLL (Screenshots)
// ==========================================
const slider = document.querySelector('.slider-track');
if (slider) {
    let isDown = false, startX = 0, scrollLeft = 0;
    slider.addEventListener('mousedown', (e) => {
        isDown = true;
        slider.style.cursor = 'grabbing';
        startX = e.pageX - slider.offsetLeft;
        scrollLeft = slider.scrollLeft;
    });
    slider.addEventListener('mouseleave', () => { isDown = false; slider.style.cursor = 'grab'; });
    slider.addEventListener('mouseup', () => { isDown = false; slider.style.cursor = 'grab'; });
    slider.addEventListener('mousemove', (e) => {
        if (!isDown) return;
        e.preventDefault();
        const x = e.pageX - slider.offsetLeft;
        slider.scrollLeft = scrollLeft - (x - startX) * 2;
    });
}

const yearEl = document.getElementById('year');
if (yearEl) yearEl.innerText = new Date().getFullYear();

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
        const hostedImg = `${baseHosted}/${fileName}`;
        previewImg.src = `badges/${fileName}`;
        previewImg.alt = spec.alt;
        previewLink.href = target;
        snippetEl.textContent = `[![${spec.alt}](${hostedImg})](${target})`;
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
            setTimeout(() => {
                copyMdBtn.innerHTML = '<span class="material-symbols-outlined">content_copy</span> Copy Markdown';
            }, 1800);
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
            setTimeout(() => {
                copyHtmlBtn.innerHTML = '<span class="material-symbols-outlined">code</span> Copy HTML';
            }, 1800);
        });
    }

    updateBadgeStudio();
})();

// ==========================================
// 9. SUPPORT CREATOR (UPI)
// ==========================================
(() => {
    const amountPills = document.querySelectorAll('.amount-pill[data-amount]');
    const upiPayLink = document.getElementById('upi-pay-link');
    const copyUpiBtn = document.getElementById('copy-upi-btn');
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
            setTimeout(() => {
                copyUpiBtn.textContent = 'Copy UPI ID';
            }, 1800);
        });
    }
})();
