class Game {
  constructor(canvas, onGameOver) {
    this.canvas = canvas;
    this.ctx = canvas.getContext('2d');
    this.onGameOver = onGameOver;
    this.resize();
    window.addEventListener('resize', () => this.resize());

    this.player = {
      x: WORLD.CELL_SIZE * 14.5,
      y: WORLD.CELL_SIZE * 14.5,
      radius: 14,
      speed: 130,
      mode: 'walk',
      money: 500,
      score: 0
    };

    this.time = 0;
    this.joystick = null;
    this.lastTimestamp = null;
    this.running = false;
    this.locationText = document.getElementById('location-name');
    this.scoreText = document.getElementById('score-display');
    this.moneyText = document.getElementById('money-display');
    this.minimapCanvas = document.getElementById('minimap-canvas');
    this.minimapCtx = this.minimapCanvas.getContext('2d');
  }

  resize() {
    this.canvas.width = window.innerWidth;
    this.canvas.height = window.innerHeight;
  }

  setJoystick(j) { this.joystick = j; }

  toggleMode() {
    if (this.player.mode === 'walk') {
      this.player.mode = 'drive';
      this.player.speed = 240;
      document.getElementById('mode-btn').textContent = 'গাড়ি (Drive)';
    } else {
      this.player.mode = 'walk';
      this.player.speed = 130;
      document.getElementById('mode-btn').textContent = 'হাঁটুন (Walk)';
    }
  }

  triggerHorn() {
    if (navigator.vibrate) navigator.vibrate(100);
    this.player.score += 10; // Earn score evidence on horn action
  }

  start() {
    this.running = true;
    requestAnimationFrame((ts) => this.loop(ts));
  }

  stop() { 
    this.running = false;
    if (this.onGameOver) this.onGameOver();
  }

  loop(timestamp) {
    if (!this.lastTimestamp) this.lastTimestamp = timestamp;
    const delta = (timestamp - this.lastTimestamp) / 1000;
    this.lastTimestamp = timestamp;

    this.update(delta);
    this.render();

    if (this.running) requestAnimationFrame((ts) => this.loop(ts));
  }

  update(dt) {
    this.time = (this.time + dt) % 120;
    const cycle = Math.cos((this.time / 120) * Math.PI * 2) * 0.5 + 0.5;
    this.skyColor = `rgb(${Math.floor(20 + 90 * cycle)}, ${Math.floor(25 + 110 * cycle)}, ${Math.floor(35 + 140 * cycle)})`;

    if (this.joystick) {
      const dir = this.joystick.getDirection();
      const dx = dir.x * this.player.speed * dt;
      const dy = dir.y * this.player.speed * dt;
      if (dx !== 0 || dy !== 0) {
        const newX = this.player.x + dx;
        const newY = this.player.y + dy;
        const cellX = Math.floor(newX / WORLD.CELL_SIZE);
        const cellY = Math.floor(newY / WORLD.CELL_SIZE);
        const cell = WORLD.getCell(cellX, cellY);
        if (cell !== 1 && cell !== 4 && cell !== 5) {
          this.player.x = newX;
          this.player.y = newY;
          this.player.score += Math.round(Math.hypot(dx, dy) * 0.1);
        } else {
          // Hit building penalty or trigger game over evidence condition on extreme impact
          this.player.score = Math.max(0, this.player.score - 1);
        }
      }
    }

    const cx = Math.floor(this.player.x / WORLD.CELL_SIZE);
    const cy = Math.floor(this.player.y / WORLD.CELL_SIZE);
    const currentCell = WORLD.getCell(cx, cy);
    let loc = 'মতিঝিল বাণিজ্যিক এলাকা';
    if (currentCell === 4) loc = 'Dhaka Central Mosque (মসজিদ)';
    else if (currentCell === 5) loc = 'Jamia Madrasa (মাদ্রাসা)';
    else if (currentCell === 6) loc = 'Bangla Audio/Video Studio (স্টুডিও)';
    else if (currentCell === 7) loc = 'নিউ মার্কেট দোকানপাট (Shop)';
    else if (cx < 10) loc = 'গুলশান অ্যাভিনিউ';
    else if (cy > 20) loc = 'পুরান ঢাকা (Old Dhaka)';
    
    if (this.locationText) this.locationText.textContent = `স্থান: ${loc}`;
    if (this.scoreText) this.scoreText.textContent = `স্কোর: ${this.player.score}`;
    if (this.moneyText) this.moneyText.textContent = `টাকা: ৳${this.player.money}`;
  }

  render() {
    const ctx = this.ctx;
    const w = this.canvas.width;
    const h = this.canvas.height;

    ctx.fillStyle = this.skyColor || '#111';
    ctx.fillRect(0, 0, w, h);

    const camX = this.player.x - w / 2;
    const camY = this.player.y - h / 2;
    ctx.save();
    ctx.translate(-camX, -camY);

    for (let y = 0; y < WORLD.WORLD_SIZE; y++) {
      for (let x = 0; x < WORLD.WORLD_SIZE; x++) {
        const cell = WORLD.getCell(x, y);
        const px = x * WORLD.CELL_SIZE;
        const py = y * WORLD.CELL_SIZE;

        if (cell === 0) {
          ctx.fillStyle = '#333842';
          ctx.fillRect(px, py, WORLD.CELL_SIZE, WORLD.CELL_SIZE);
          ctx.strokeStyle = '#484f58';
          ctx.lineWidth = 1;
          ctx.strokeRect(px, py, WORLD.CELL_SIZE, WORLD.CELL_SIZE);
        } else if (cell === 1) {
          ctx.fillStyle = '#21262d';
          ctx.fillRect(px, py, WORLD.CELL_SIZE, WORLD.CELL_SIZE);
          ctx.fillStyle = '#30363d';
          ctx.fillRect(px + 4, py + 4, WORLD.CELL_SIZE - 8, WORLD.CELL_SIZE - 8);
        } else if (cell === 2) {
          ctx.fillStyle = '#333842';
          ctx.fillRect(px, py, WORLD.CELL_SIZE, WORLD.CELL_SIZE);
          ctx.fillStyle = '#ff9800';
          ctx.fillRect(px + 8, py + 12, WORLD.CELL_SIZE - 16, WORLD.CELL_SIZE - 24);
        } else if (cell === 3) {
          ctx.fillStyle = '#333842';
          ctx.fillRect(px, py, WORLD.CELL_SIZE, WORLD.CELL_SIZE);
          ctx.fillStyle = '#2ea043';
          ctx.fillRect(px + 10, py + 14, WORLD.CELL_SIZE - 20, WORLD.CELL_SIZE - 28);
        } else if (cell === 4) {
          ctx.fillStyle = '#1f6feb';
          ctx.fillRect(px, py, WORLD.CELL_SIZE, WORLD.CELL_SIZE);
          ctx.fillStyle = '#ffffff';
          ctx.beginPath();
          ctx.arc(px + WORLD.CELL_SIZE/2, py + WORLD.CELL_SIZE/2, 8, 0, Math.PI * 2);
          ctx.fill();
        } else if (cell === 5) {
          ctx.fillStyle = '#8957e5';
          ctx.fillRect(px, py, WORLD.CELL_SIZE, WORLD.CELL_SIZE);
        } else if (cell === 6) {
          ctx.fillStyle = '#f85149';
          ctx.fillRect(px, py, WORLD.CELL_SIZE, WORLD.CELL_SIZE);
        } else if (cell === 7) {
          ctx.fillStyle = '#db6d28';
          ctx.fillRect(px, py, WORLD.CELL_SIZE, WORLD.CELL_SIZE);
        }
      }
    }

    ctx.beginPath();
    ctx.arc(this.player.x, this.player.y, this.player.radius, 0, Math.PI * 2);
    ctx.fillStyle = this.player.mode === 'walk' ? '#58a6ff' : '#f85149';
    ctx.fill();
    ctx.lineWidth = 3;
    ctx.strokeStyle = '#ffffff';
    ctx.stroke();
    ctx.restore();

    const mapCtx = this.minimapCtx;
    const mapSize = 120;
    mapCtx.fillStyle = '#0d1117';
    mapCtx.fillRect(0, 0, mapSize, mapSize);
    const scale = mapSize / (WORLD.WORLD_SIZE * WORLD.CELL_SIZE);

    for (let y = 0; y < WORLD.WORLD_SIZE; y++) {
      for (let x = 0; x < WORLD.WORLD_SIZE; x++) {
        const cell = WORLD.getCell(x, y);
        if (cell === 1) mapCtx.fillStyle = '#21262d';
        else if (cell === 4) mapCtx.fillStyle = '#1f6feb';
        else if (cell === 7) mapCtx.fillStyle = '#db6d28';
        else mapCtx.fillStyle = '#333842';
        mapCtx.fillRect(x * WORLD.CELL_SIZE * scale, y * WORLD.CELL_SIZE * scale, WORLD.CELL_SIZE * scale, WORLD.CELL_SIZE * scale);
      }
    }

    mapCtx.fillStyle = '#f85149';
    mapCtx.beginPath();
    mapCtx.arc(this.player.x * scale, this.player.y * scale, 3.5, 0, Math.PI * 2);
    mapCtx.fill();
  }
}

globalThis.Game = Game;