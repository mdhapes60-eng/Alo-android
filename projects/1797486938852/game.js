// Core 2D "3D" engine – draws a tiny city block and a controllable avatar
class Game {
  constructor(canvas) {
    this.canvas = canvas;
    this.ctx = canvas.getContext('2d');
    this.resize();
    window.addEventListener('resize', () => this.resize());

    // Player state
    this.player = {
      x: WORLD.CELL_SIZE * 10 + WORLD.CELL_SIZE / 2,
      y: WORLD.CELL_SIZE * 10 + WORLD.CELL_SIZE / 2,
      radius: 12,
      speed: 120, // pixels per second (walk)
      mode: 'walk' // or 'drive'
    };

    // Day‑night cycle (simple sinusoidal background color)
    this.time = 0; // seconds

    // Bind joystick later in main.js
    this.joystick = null;
    this.lastTimestamp = null;
    this.running = false;
  }

  resize() {
    this.canvas.width = window.innerWidth;
    this.canvas.height = window.innerHeight;
  }

  setJoystick(j) { this.joystick = j; }

  toggleMode() {
    if (this.player.mode === 'walk') {
      this.player.mode = 'drive';
      this.player.speed = 200;
    } else {
      this.player.mode = 'walk';
      this.player.speed = 120;
    }
  }

  start() {
    this.running = true;
    requestAnimationFrame((ts) => this.loop(ts));
  }

  stop() { this.running = false; }

  loop(timestamp) {
    if (!this.lastTimestamp) this.lastTimestamp = timestamp;
    const delta = (timestamp - this.lastTimestamp) / 1000; // seconds
    this.lastTimestamp = timestamp;

    this.update(delta);
    this.render();

    if (this.running) requestAnimationFrame((ts) => this.loop(ts));
  }

  update(dt) {
    // Update day/night (0..1 -> midnight..noon..midnight)
    this.time = (this.time + dt) % 60; // full cycle = 60 sec
    const cycle = Math.cos((this.time / 60) * Math.PI * 2) * 0.5 + 0.5; // 0..1
    this.bgColor = `rgb(${Math.floor(30 + 100 * cycle)}, ${Math.floor(30 + 80 * cycle)}, ${Math.floor(30 + 60 * cycle)})`;

    // Move player according to joystick direction
    if (this.joystick) {
      const dir = this.joystick.getDirection(); // -1 .. 1
      const dx = dir.x * this.player.speed * dt;
      const dy = dir.y * this.player.speed * dt;
      if (dx !== 0 || dy !== 0) {
        const newX = this.player.x + dx;
        const newY = this.player.y + dy;
        // Simple collision with buildings (cell value 1)
        const cellX = Math.floor(newX / WORLD.CELL_SIZE);
        const cellY = Math.floor(newY / WORLD.CELL_SIZE);
        const cell = WORLD.getCell(cellX, cellY);
        if (cell !== 1) {
          this.player.x = newX;
          this.player.y = newY;
        }
      }
    }
  }

  render() {
    const ctx = this.ctx;
    const w = this.canvas.width;
    const h = this.canvas.height;
    // Clear background
    ctx.fillStyle = this.bgColor || '#222';
    ctx.fillRect(0, 0, w, h);

    // Translate so player stays centered (camera follow)
    const camX = this.player.x - w / 2;
    const camY = this.player.y - h / 2;
    ctx.save();
    ctx.translate(-camX, -camY);

    // Draw grid (roads)
    for (let y = 0; y < WORLD.WORLD_SIZE; y++) {
      for (let x = 0; x < WORLD.WORLD_SIZE; x++) {
        const cell = WORLD.getCell(x, y);
        const px = x * WORLD.CELL_SIZE;
        const py = y * WORLD.CELL_SIZE;
        if (cell === 0) {
          ctx.fillStyle = '#555'; // road
          ctx.fillRect(px, py, WORLD.CELL_SIZE, WORLD.CELL_SIZE);
        } else if (cell === 1) {
          ctx.fillStyle = '#2e2e2e'; // building
          ctx.fillRect(px, py, WORLD.CELL_SIZE, WORLD.CELL_SIZE);
        } else if (cell === 2) {
          ctx.fillStyle = '#ff9800'; // rickshaw
          ctx.fillRect(px + 4, py + 8, WORLD.CELL_SIZE - 8, WORLD.CELL_SIZE - 16);
        } else if (cell === 3) {
          ctx.fillStyle = '#8bc34a'; // cycle
          ctx.fillRect(px + 8, py + 12, WORLD.CELL_SIZE - 16, WORLD.CELL_SIZE - 24);
        }
      }
    }

    // Draw player (human‑like circle)
    ctx.beginPath();
    ctx.arc(this.player.x, this.player.y, this.player.radius, 0, Math.PI * 2);
    ctx.fillStyle = '#03a9f4';
    ctx.fill();
    ctx.lineWidth = 2;
    ctx.strokeStyle = '#fff';
    ctx.stroke();
    ctx.restore();

    // Mini‑map (top‑left)
    const mapSize = 120;
    const mapCtx = ctx;
    mapCtx.save();
    mapCtx.translate(5, 5);
    mapCtx.fillStyle = '#000';
    mapCtx.fillRect(0, 0, mapSize, mapSize);
    const scale = mapSize / (WORLD.WORLD_SIZE * WORLD.CELL_SIZE);
    // draw cells on minimap
    for (let y = 0; y < WORLD.WORLD_SIZE; y++) {
      for (let x = 0; x < WORLD.WORLD_SIZE; x++) {
        const cell = WORLD.getCell(x, y);
        if (cell === 1) mapCtx.fillStyle = '#222';
        else if (cell === 0) mapCtx.fillStyle = '#777';
        else mapCtx.fillStyle = '#ff5722';
        mapCtx.fillRect(x * WORLD.CELL_SIZE * scale, y * WORLD.CELL_SIZE * scale, WORLD.CELL_SIZE * scale, WORLD.CELL_SIZE * scale);
      }
    }
    // player dot on minimap
    mapCtx.fillStyle = '#03a9f4';
    mapCtx.beginPath();
    mapCtx.arc(this.player.x * scale, this.player.y * scale, 3, 0, Math.PI * 2);
    mapCtx.fill();
    mapCtx.restore();
  }
}

globalThis.Game = Game;