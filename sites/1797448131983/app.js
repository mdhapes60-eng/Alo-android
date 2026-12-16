/* app.js – Handles form validation, canvas rendering, PNG download and gallery interaction */

document.addEventListener('DOMContentLoaded', function () {
  // ==== DOM ELEMENTS ==== //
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
  const galleryContainer = document.getElementById('galleryContainer');

  // ==== STATE ==== //
  const designs = [
    {
      name: 'Classic Blue',
      text: 'Alice',
      font: 'Arial, sans-serif',
      size: 72,
      textColor: '#ffffff',
      bgColor: '#007bff'
    },
    {
      name: 'Retro Comic',
      text: 'Bob',
      font: "'Comic Sans MS', cursive, sans-serif",
      size: 64,
      textColor: '#ffeb3b',
      bgColor: '#d32f2f'
    },
    {
      name: 'Elegant Georgia',
      text: 'Catherine',
      font: 'Georgia, serif',
      size: 80,
      textColor: '#212121',
      bgColor: '#ffeb3b'
    },
    {
      name: 'Monospace Tech',
      text: 'DevOps',
      font: "'Courier New', monospace",
      size: 68,
      textColor: '#00e676',
      bgColor: '#263238'
    }
  ];

  // ==== UTILITIES ==== //
  function updateSizeOutput() {
    sizeOutput.textContent = sizeRange.value;
  }

  function validateName() {
    const value = nameInput.value.trim();
    if (value === '') {
      nameError.textContent = 'Name cannot be empty.';
      return false;
    }
    nameError.textContent = '';
    return true;
  }

  // Render the main banner canvas based on current form values
  function renderBanner() {
    if (!validateName()) return false;
    const text = nameInput.value.trim();
    const font = fontSelect.value;
    const fontSize = parseInt(sizeRange.value, 10);
    const textColor = colorPicker.value;
    const bgColor = bgColorPicker.value;

    // Clear canvas
    ctx.clearRect(0, 0, canvas.width, canvas.height);
    // Background
    ctx.fillStyle = bgColor;
    ctx.fillRect(0, 0, canvas.width, canvas.height);
    // Text
    ctx.fillStyle = textColor;
    ctx.textAlign = 'center';
    ctx.textBaseline = 'middle';
    ctx.font = `${fontSize}px ${font}`;
    ctx.fillText(text, canvas.width / 2, canvas.height / 2);
    return true;
  }

  // Render a small preview canvas for a gallery design
  function renderPreview(design, previewCanvas) {
    const pCtx = previewCanvas.getContext('2d');
    const w = previewCanvas.width;
    const h = previewCanvas.height;
    // Background
    pCtx.fillStyle = design.bgColor;
    pCtx.fillRect(0, 0, w, h);
    // Text
    pCtx.fillStyle = design.textColor;
    pCtx.textAlign = 'center';
    pCtx.textBaseline = 'middle';
    pCtx.font = `${design.size * 0.3}px ${design.font}`; // scaled down for preview
    pCtx.fillText(design.text, w / 2, h / 2);
  }

  // Apply a design from the gallery to the form & render it
  function applyDesign(design) {
    nameInput.value = design.text;
    fontSelect.value = design.font;
    sizeRange.value = design.size;
    updateSizeOutput();
    colorPicker.value = design.textColor;
    bgColorPicker.value = design.bgColor;
    // Trigger rendering
    const ok = renderBanner();
    downloadBtn.disabled = !ok;
  }

  // Populate gallery UI
  function populateGallery() {
    designs.forEach((design, idx) => {
      const card = document.createElement('div');
      card.className = 'gallery-card';

      const preview = document.createElement('canvas');
      preview.width = 240;
      preview.height = 60;
      renderPreview(design, preview);

      const title = document.createElement('p');
      title.textContent = design.name;
      title.style.fontWeight = '600';
      title.style.marginBottom = '0.5rem';

      const btn = document.createElement('button');
      btn.type = 'button';
      btn.textContent = 'Use this design';
      btn.addEventListener('click', () => applyDesign(design));

      card.appendChild(preview);
      card.appendChild(title);
      card.appendChild(btn);
      galleryContainer.appendChild(card);
    });
  }

  // ==== EVENT LISTENERS ==== //
  sizeRange.addEventListener('input', updateSizeOutput);
  nameInput.addEventListener('input', validateName);
  generateBtn.addEventListener('click', function () {
    const ok = renderBanner();
    downloadBtn.disabled = !ok;
  });
  downloadBtn.addEventListener('click', function () {
    const link = document.createElement('a');
    link.download = `${nameInput.value.trim() || 'banner'}.png`;
    link.href = canvas.toDataURL('image/png');
    link.click();
  });

  // Enable Enter key on all input elements to trigger generation
  const formElements = [nameInput, fontSelect, sizeRange, colorPicker, bgColorPicker];
  formElements.forEach(el => {
    el.addEventListener('keypress', function (e) {
      if (e.key === 'Enter') {
        e.preventDefault();
        generateBtn.click();
      }
    });
  });

  // ==== INITIALISATION ==== //
  updateSizeOutput();
  populateGallery();
});