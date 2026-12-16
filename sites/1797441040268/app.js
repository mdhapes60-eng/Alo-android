// Mobile navigation toggle
const navToggle = document.querySelector('.nav-toggle');
const navList = document.querySelector('.nav-list');
navToggle.addEventListener('click', () => {
  navList.classList.toggle('active');
});

// Smooth scroll for nav links (fallback for older browsers)
document.querySelectorAll('.nav-link').forEach(link => {
  link.addEventListener('click', e => {
    e.preventDefault();
    const targetId = link.getAttribute('href').substring(1);
    const targetEl = document.getElementById(targetId);
    if (targetEl) {
      const offsetTop = targetEl.offsetTop - document.querySelector('.site-header').offsetHeight;
      window.scrollTo({ top: offsetTop, behavior: 'smooth' });
    }
    // Close mobile menu after click
    if (navList.classList.contains('active')) {
      navList.classList.remove('active');
    }
  });
});

// CTA button scrolls to About section
const ctaBtn = document.querySelector('.cta-btn');
ctaBtn.addEventListener('click', () => {
  const aboutSection = document.getElementById('about');
  const offsetTop = aboutSection.offsetTop - document.querySelector('.site-header').offsetHeight;
  window.scrollTo({ top: offsetTop, behavior: 'smooth' });
});

// Form validation
const form = document.getElementById('contactForm');
const nameInput = document.getElementById('name');
const emailInput = document.getElementById('email');
const messageInput = document.getElementById('message');
const nameError = document.getElementById('nameError');
const emailError = document.getElementById('emailError');
const messageError = document.getElementById('messageError');
const formSuccess = document.getElementById('formSuccess');

function showError(elem, message) {
  elem.textContent = message;
}
function clearError(elem) {
  elem.textContent = '';
}

form.addEventListener('submit', e => {
  e.preventDefault();
  let valid = true;

  // Name validation
  if (nameInput.value.trim().length < 2) {
    showError(nameError, 'কমপক্ষে ২ অক্ষর লিখুন');
    valid = false;
  } else {
    clearError(nameError);
  }

  // Email validation
  const emailPattern = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
  if (!emailPattern.test(emailInput.value.trim())) {
    showError(emailError, 'সঠিক ই-মেইল লিখুন');
    valid = false;
  } else {
    clearError(emailError);
  }

  // Message validation
  if (messageInput.value.trim().length < 10) {
    showError(messageError, 'কমপক্ষে ১০ অক্ষর লিখুন');
    valid = false;
  } else {
    clearError(messageError);
  }

  if (valid) {
    formSuccess.hidden = false;
    form.reset();
    setTimeout(() => { formSuccess.hidden = true; }, 4000);
  }
});
