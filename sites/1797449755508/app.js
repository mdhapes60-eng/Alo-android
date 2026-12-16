// ------------------------------------------------------------
// Helper: copy text to clipboard with fallback
// ------------------------------------------------------------
function copyToClipboard(text) {
  if (!navigator.clipboard) {
    // Fallback for older browsers
    const textarea = document.createElement('textarea');
    textarea.value = text;
    textarea.style.position = 'fixed'; // avoid scrolling to bottom
    document.body.appendChild(textarea);
    textarea.focus();
    textarea.select();
    try {
      document.execCommand('copy');
    } catch (err) {
      console.error('Fallback: Oops, unable to copy', err);
    }
    document.body.removeChild(textarea);
    return;
  }
  navigator.clipboard.writeText(text).catch(err => {
    console.error('Async: Could not copy text: ', err);
  });
}

// ------------------------------------------------------------
// Upside‑Down character map (must be defined before use)
// ------------------------------------------------------------
const upsideMap = {
  a: 'ɐ', b: 'q', c: 'ɔ', d: 'p', e: 'ǝ', f: 'ɟ', g: 'ƃ', h: 'ɥ', i: 'ᴉ', j: 'ɾ', k: 'ʞ', l: 'ʃ', m: 'ɯ', n: 'u', o: 'o', p: 'd', q: 'b', r: 'ɹ', s: 's', t: 'ʇ', u: 'n', v: 'ʌ', w: 'ʍ', x: 'x', y: 'ʎ', z: 'z',
  A: '∀', B: '𐐒', C: 'Ɔ', D: 'p', E: 'Ǝ', F: 'Ⅎ', G: 'פ', H: 'H', I: 'I', J: 'ſ', K: 'ʞ', L: '˥', M: 'W', N: 'N', O: 'O', P: 'Ԁ', Q: 'Q', R: 'ᴚ', S: 'S', T: '┴', U: '∩', V: 'Λ', W: 'M', X: 'X', Y: '⅄', Z: 'Z',
  '0': '0', '1': 'Ɩ', '2': 'ᄅ', '3': 'Ɛ', '4': 'ㄣ', '5': 'ϛ', '6': '9', '7': 'ㄥ', '8': '8', '9': '6'
};

// ------------------------------------------------------------
// Style transformation functions
// ------------------------------------------------------------
const styles = [
  { name: 'Normal', fn: s => s },
  {
    name: 'Bubble',
    fn: s => s.replace(/./g, c => {
      const code = c.charCodeAt(0);
      // Digits 0‑9 -> Unicode “Enclosed Alphanumeric Supplement” (0x1F600‑0x1F60F)
      if (code >= 48 && code <= 57) {
        return String.fromCharCode(code + 0x1F600 - 0x30);
      }
      return c;
    })
  },
  {
    name: 'Leet',
    fn: s => s.replace(/[aAeEiIoOsStTgG]/g, c => ({
      a: '4', A: '4', e: '3', E: '3', i: '1', I: '1', o: '0', O: '0', s: '5', S: '5', t: '7', T: '7', g: '9', G: '9'
    }[c] || c))
  },
  {
    name: 'Cursive',
    fn: s => s.replace(/[a-z]/g, c => String.fromCharCode(c.charCodeAt(0) + 0x1D44E - 0x61))
  },
  { name: 'Upside‑Down', fn: s => s.split('').reverse().map(c => upsideMap[c] || c).join('') },
  { name: 'Reversed', fn: s => s.split('').reverse().join('') },
  { name: 'Small Caps', fn: s => s.replace(/[a-z]/g, c => c.toUpperCase()) }
];

// ------------------------------------------------------------
// DOM Elements
// ------------------------------------------------------------
const generateBtn = document.getElementById('generateBtn');
const nameInput = document.getElementById('nameInput');
const resultsSection = document.getElementById('resultsSection');
const stylesContainer = document.getElementById('stylesContainer');
const copyAllBtn = document.getElementById('copyAllBtn');
const errorState = document.getElementById('errorState');

// ------------------------------------------------------------
// Form handling – prevents page reload & adds validation
// ------------------------------------------------------------
const generatorForm = document.getElementById('generatorForm');
if (generatorForm) {
  generatorForm.addEventListener('submit', e => {
    e.preventDefault();
    generateStyles();
  });
}

// ------------------------------------------------------------
// Core generation logic
// ------------------------------------------------------------
function generateStyles() {
  const raw = nameInput.value.trim();
  if (!raw) {
    // Show friendly error, hide previous results
    errorState.classList.remove('hidden');
    resultsSection.hidden = true;
    copyAllBtn.disabled = true;
    stylesContainer.innerHTML = '';
    return;
  }

  errorState.classList.add('hidden');
  resultsSection.hidden = false;

  // Clear previous cards
  stylesContainer.innerHTML = '';

  styles.forEach(style => {
    const card = document.createElement('div');
    card.className = 'style-card';

    const title = document.createElement('h3');
    title.textContent = style.name;
    card.appendChild(title);

    const output = document.createElement('p');
    output.textContent = style.fn(raw);
    card.appendChild(output);

    const copyBtn = document.createElement('button');
    copyBtn.type = 'button';
    copyBtn.className = 'copy-btn';
    copyBtn.textContent = 'Copy';
    copyBtn.addEventListener('click', () => {
      copyToClipboard(output.textContent);
      // Simple visual feedback
      copyBtn.textContent = 'Copied!';
      setTimeout(() => (copyBtn.textContent = 'Copy'), 1500);
    });
    card.appendChild(copyBtn);

    stylesContainer.appendChild(card);
  });

  // Enable "Copy All" after we have at least one result
  copyAllBtn.disabled = false;
}

// ------------------------------------------------------------
// Copy all button handler
// ------------------------------------------------------------
copyAllBtn.addEventListener('click', () => {
  const texts = Array.from(document.querySelectorAll('.style-card p'))
    .map(p => p.textContent)
    .join('\n');
  if (texts) {
    copyToClipboard(texts);
    alert('All styles copied to clipboard!');
  }
});

// ------------------------------------------------------------
// Accessibility: Enter key inside the input also triggers generation
// ------------------------------------------------------------
nameInput.addEventListener('keypress', e => {
  if (e.key === 'Enter') {
    e.preventDefault();
    generateStyles();
  }
});

// ------------------------------------------------------------
// Optional: Highlight current navigation link based on scroll (enhancement)
// ------------------------------------------------------------
const navLinks = document.querySelectorAll('.nav-link');
function setActiveNav() {
  const scrollPos = window.scrollY + 80; // offset for header height
  document.querySelectorAll('section[id]').forEach(section => {
    const top = section.offsetTop;
    const bottom = top + section.offsetHeight;
    const id = section.getAttribute('id');
    if (scrollPos >= top && scrollPos < bottom) {
      navLinks.forEach(link => {
        link.classList.toggle('active', link.getAttribute('href') === `#${id}`);
        link.setAttribute('aria-current', link.classList.contains('active') ? 'page' : 'false');
      });
    }
  });
}
window.addEventListener('scroll', setActiveNav);
setActiveNav();
