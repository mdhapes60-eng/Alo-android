/* app.js – Handles form validation, canvas rendering and PNG download */

document.addEventListener('DOMContentLoaded', function () {
  const nameInput = document.getElementById('nameInput');
  const nameError = document.getElementById('nameError');
  const fontSelect = document.getElementById('fontSelect');
  const sizeRange = document.getElementById('sizeRange');
  const sizeOutput = document.getElementById('sizeOutput');
  const colorPicker = document.getElementById('colorPicker');
  const bgColorPicker = document.getElementById('bgColorPicker');
  const generateBtn = document.getElementById('generateBtn');
  const downloadBtn = document.getElementById('downloadBtn');
  const canvas = document.getElementById('bannerCanvas');
  const ctx = canvas.getContext('2d');

  // Update size output live
  sizeRange.addEventListener('input', () => {
    sizeOutput.textContent = sizeRange.value;
  });

  // Simple validation helper
  function validateName() {
    const value = nameInput.value.trim();
    if (value === '') {
      nameError.textContent = 'Name cannot be empty.';
      return false;
    }
    nameError.textContent = '';
    return true;
  }

  nameInput.addEventListener('input', validateName);

  // Render banner on canvas
  function renderBanner() {
    if (!validateName()) return false;
    const text = nameInput.value.trim();
    const font = fontSelect.value;
    const fontSize = parseInt(sizeRange.value, 10);
    const textColor = colorPicker.value;
    const bgColor = bgColorPicker.value;

    // Clear canvas
    ctx.clearRect(0, 0, canvas.width, canvas.height);

    // Fill background
    ctx.fillStyle = bgColor;
    ctx.fillRect(0, 0, canvas.width, canvas.height);

    // Set text properties
    ctx.fillStyle = textColor;
    ctx.textAlign = 'center';
    ctx.textBaseline = 'middle';
    ctx.font = `${fontSize}px ${font}`;

    // Draw text in the middle
    ctx.fillText(text, canvas.width / 2, canvas.height / 2);
    return true;
  }

  generateBtn.addEventListener('click', function () {
    const ok = renderBanner();
    downloadBtn.disabled = !ok;
  });

  // Download as PNG
  downloadBtn.addEventListener('click', function () {
    const link = document.createElement('a');
    link.download = `${nameInput.value.trim() || 'banner'}.png`;
    link.href = canvas.toDataURL('image/png');
    link.click();
  });

  // Accessibility: allow Enter key to trigger generation when focus is on any input
  const formElements = [nameInput, fontSelect, sizeRange, colorPicker, bgColorPicker];
  formElements.forEach(el => {
    el.addEventListener('keypress', function (e) {
      if (e.key === 'Enter') {
        e.preventDefault();
        generateBtn.click();
      }
    });
  });
});
