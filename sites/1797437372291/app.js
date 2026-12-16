document.addEventListener('DOMContentLoaded', () => {
  const form = document.getElementById('stylizer-form');
  const nameInput = document.getElementById('name-input');
  const nameError = document.getElementById('name-error');
  const styleSelect = document.getElementById('style-select');
  const resultSection = document.getElementById('result-section');
  const output = document.getElementById('styled-output');
  const copyBtn = document.getElementById('copy-btn');

  function stylize(text, style) {
    switch (style) {
      case 'uppercase':
        return text.toUpperCase();
      case 'reverse':
        return text.split('').reverse().join('');
      case 'leet':
        return text.replace(/[aAeEiIoOsStT]/g, ch => {
          const map = {
            a: '4', A: '4',
            e: '3', E: '3',
            i: '1', I: '1',
            o: '0', O: '0',
            s: '5', S: '5',
            t: '7', T: '7'
          };
          return map[ch] || ch;
        });
      case 'fancy':
        const fancyMap = {
          a: '𝒶', b: '𝒷', c: '𝒸', d: '𝒹', e: '𝑒', f: '𝒻', g: '𝑔', h: '𝒽', i: '𝒾', j: '𝒿', k: '𝓀', l: '𝓁', m: '𝓂', n: '𝓃', o: '𝑜', p: '𝓅', q: '𝓆', r: '𝓇', s: '𝓈', t: '𝓉', u: '𝓊', v: '𝓋', w: '𝓌', x: '𝓍', y: '𝓎', z: '𝓏',
          A: '𝒜', B: '𝓑', C: '𝒞', D: '𝒟', E: '𝑬', F: '𝒡', G: '𝒢', H: '𝓗', I: '𝓘', J: '𝒥', K: '𝓚', L: '𝓛', M: '𝓜', N: '𝓝', O: '𝒪', P: '𝒫', Q: '𝒬', R: '𝑹', S: '𝒮', T: '𝒯', U: '𝒰', V: '𝒱', W: '𝒲', X: '𝒳', Y: '𝒴', Z: '𝒵'
        };
        return text.split('').map(ch => fancyMap[ch] || ch).join('');
      default:
        return text;
    }
  }

  form.addEventListener('submit', e => {
    e.preventDefault();
    const name = nameInput.value.trim();
    if (!name) {
      nameError.textContent = 'Please enter a name.';
      return;
    }
    nameError.textContent = '';
    const style = styleSelect.value;
    const styled = stylize(name, style);
    output.textContent = styled;
    resultSection.classList.remove('hidden');
  });

  copyBtn.addEventListener('click', () => {
    const text = output.textContent;
    if (!navigator.clipboard) {
      // fallback for older browsers
      const textarea = document.createElement('textarea');
      textarea.value = text;
      document.body.appendChild(textarea);
      textarea.select();
      try {
        document.execCommand('copy');
        alert('Copied to clipboard!');
      } catch (err) {
        alert('Copy failed.');
      }
      document.body.removeChild(textarea);
      return;
    }
    navigator.clipboard.writeText(text).then(() => {
      alert('Copied to clipboard!');
    }).catch(() => {
      alert('Copy failed.');
    });
  });
});