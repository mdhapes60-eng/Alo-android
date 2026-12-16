// app.js – Handles navigation, CTA, service‑detail alerts and contact form validation

document.addEventListener('DOMContentLoaded', () => {
    // Mobile navigation toggle
    const navToggle = document.querySelector('.nav-toggle');
    const navList = document.getElementById('navList');

    const setNavState = (expanded) => {
        navList.classList.toggle('show', expanded);
        navList.setAttribute('aria-hidden', String(!expanded));
        navToggle.setAttribute('aria-expanded', String(expanded));
    };

    // Click toggle
    navToggle?.addEventListener('click', () => {
        const isExpanded = navToggle.getAttribute('aria-expanded') === 'true';
        setNavState(!isExpanded);
    });

    // Keyboard accessibility for toggle (Enter / Space)
    navToggle?.addEventListener('keydown', (e) => {
        if (e.key === 'Enter' || e.key === ' ') {
            e.preventDefault();
            const isExpanded = navToggle.getAttribute('aria-expanded') === 'true';
            setNavState(!isExpanded);
        }
    });

    // Smooth scroll for all internal navigation links
    document.querySelectorAll('a.nav-link').forEach(link => {
        link.addEventListener('click', e => {
            e.preventDefault();
            const targetId = link.getAttribute('href').substring(1);
            const targetEl = document.getElementById(targetId);
            if (targetEl) {
                targetEl.scrollIntoView({ behavior: 'smooth' });
            }
            // Close mobile menu after navigation
            setNavState(false);
        });
    });

    // CTA button – scroll to Services section
    const ctaBtn = document.getElementById('ctaBtn');
    ctaBtn?.addEventListener('click', () => {
        const services = document.getElementById('services');
        services.scrollIntoView({ behavior: 'smooth' });
    });

    // Service "Learn More" buttons – alert (replace with modal in production)
    const serviceButtons = document.querySelectorAll('.service-btn');
    serviceButtons.forEach(btn => {
        const showInfo = () => {
            const type = btn.dataset.service;
            let msg = '';
            switch (type) {
                case 'calligraphy':
                    msg = 'Our hand‑drawn calligraphy is crafted with premium ink and traditional brushes.'; break;
                case 'digital':
                    msg = 'Digital lettering is delivered in SVG, PNG and PDF formats – ready for any use.'; break;
                case 'brand':
                    msg = 'We create cohesive brand identities that reflect the spirit of your name.'; break;
                default:
                    msg = 'More information available upon contacting us directly.';
            }
            alert(msg);
        };
        btn.addEventListener('click', showInfo);
        // Keyboard support (Enter / Space)
        btn.addEventListener('keydown', (e) => {
            if (e.key === 'Enter' || e.key === ' ') {
                e.preventDefault();
                showInfo();
            }
        });
    });

    // Contact form validation
    const form = document.getElementById('contactForm');
    const statusDiv = document.getElementById('formStatus');
    form?.addEventListener('submit', e => {
        e.preventDefault();
        // Clear previous error messages
        ['name', 'email', 'message'].forEach(id => {
            const errEl = document.getElementById('error-' + id);
            if (errEl) errEl.textContent = '';
        });
        statusDiv.textContent = '';
        statusDiv.style.color = '';

        const name = form.name.value.trim();
        const email = form.email.value.trim();
        const message = form.message.value.trim();
        let valid = true;

        if (!name) {
            document.getElementById('error-name').textContent = 'Please enter your name.';
            valid = false;
        }
        if (!email) {
            document.getElementById('error-email').textContent = 'Please enter your email.';
            valid = false;
        } else if (!/^\S+@\S+\.\S+$/.test(email)) {
            document.getElementById('error-email').textContent = 'Enter a valid email address.';
            valid = false;
        }
        if (!message) {
            document.getElementById('error-message').textContent = 'Message cannot be empty.';
            valid = false;
        }

        if (valid) {
            // Simulated successful submission (replace with real request in production)
            statusDiv.style.color = '#28a745';
            statusDiv.textContent = 'Thank you! Your message has been sent.';
            form.reset();
        } else {
            statusDiv.style.color = '#dc3545';
            statusDiv.textContent = 'Please fix the errors above.';
        }
    });
});