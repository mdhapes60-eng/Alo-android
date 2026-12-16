(function() {
  const canvas = document.getElementById('gameCanvas');
  const ctx = canvas.getContext('2d');
  const DPI = window.devicePixelRatio || 1;
  const WIDTH = 800;
  const HEIGHT = 600;
  canvas.width = WIDTH * DPI;
  canvas.height = HEIGHT * DPI;
  canvas.style.width = WIDTH + 'px';
  canvas.style.height = HEIGHT + 'px';
  ctx.scale(DPI, DPI);

  const questions = [
    { text: "Capital of France?", options: ["Berlin", "London", "Paris", "Madrid"], answer: 2 },
    { text: "2 + 2 = ?", options: ["3", "4", "5", "22"], answer: 1 },
    { text: "Largest planet?", options: ["Mars", "Earth", "Jupiter", "Saturn"], answer: 2 },
    { text: "HTML stands for?", options: ["Hyper Text Markup Language", "Hyper Transfer Markup Language", "Home Tool Markup Language", "Hyperlink Text Mark Language"], answer: 0 }
  ];
  let current = 0;
  let locked = false; // prevents input while showing feedback

  function draw() {
    ctx.clearRect(0, 0, WIDTH, HEIGHT);
    ctx.fillStyle = '#000';
    ctx.font = '24px Arial';
    ctx.textAlign = 'center';
    ctx.fillText('Question ' + (current + 1) + '/' + questions.length, WIDTH / 2, 40);

    const q = questions[current];
    ctx.font = '28px Arial';
    ctx.fillText(q.text, WIDTH / 2, 100);

    // draw options
    const optHeight = 50;
    const optGap = 20;
    const startY = 150;
    ctx.font = '22px Arial';
    q.options.forEach((opt, i) => {
      const y = startY + i * (optHeight + optGap);
      ctx.fillStyle = '#eee';
      ctx.fillRect(150, y, WIDTH - 300, optHeight);
      ctx.strokeStyle = '#333';
      ctx.strokeRect(150, y, WIDTH - 300, optHeight);
      ctx.fillStyle = '#000';
      ctx.textAlign = 'left';
      ctx.fillText((i + 1) + '. ' + opt, 170, y + 33);
    });
  }

  function checkAnswer(index) {
    if (locked) return;
    locked = true;
    const q = questions[current];
    const correct = index === q.answer;
    // highlight
    const optHeight = 50;
    const optGap = 20;
    const startY = 150 + index * (optHeight + optGap);
    ctx.fillStyle = correct ? 'rgba(0,200,0,0.4)' : 'rgba(200,0,0,0.4)';
    ctx.fillRect(150, startY, WIDTH - 300, optHeight);
    setTimeout(() => {
      current = (current + 1) % questions.length;
      locked = false;
      draw();
    }, 1200);
  }

  // mouse / touch handling
  function getOptionAt(x, y) {
    const optHeight = 50;
    const optGap = 20;
    const startY = 150;
    for (let i = 0; i < 4; i++) {
      const top = startY + i * (optHeight + optGap);
      if (x >= 150 && x <= WIDTH - 150 && y >= top && y <= top + optHeight) {
        return i;
      }
    }
    return -1;
  }

  canvas.addEventListener('click', function(e) {
    const rect = canvas.getBoundingClientRect();
    const x = (e.clientX - rect.left) * DPI;
    const y = (e.clientY - rect.top) * DPI;
    const opt = getOptionAt(x, y);
    if (opt !== -1) checkAnswer(opt);
  });

  canvas.addEventListener('touchstart', function(e) {
    e.preventDefault();
    const touch = e.touches[0];
    const rect = canvas.getBoundingClientRect();
    const x = (touch.clientX - rect.left) * DPI;
    const y = (touch.clientY - rect.top) * DPI;
    const opt = getOptionAt(x, y);
    if (opt !== -1) checkAnswer(opt);
  }, {passive:false});

  // keyboard handling (1-4)
  window.addEventListener('keydown', function(e) {
    if (e.key >= '1' && e.key <= '4') {
      const idx = parseInt(e.key, 10) - 1;
      checkAnswer(idx);
    }
  });

  draw();
})();
