// Simple virtual joystick – works with mouse and touch
class Joystick {
  constructor(containerId) {
    this.container = document.getElementById(containerId);
    this.radius = this.container.offsetWidth / 2;
    this.center = { x: this.radius, y: this.radius };
    this.stick = document.createElement('div');
    this.stick.style.position = 'absolute';
    this.stick.style.width = '60px';
    this.stick.style.height = '60px';
    this.stick.style.background = 'rgba(255,255,255,0.7)';
    this.stick.style.borderRadius = '50%';
    this.stick.style.left = `${this.center.x - 30}px`;
    this.stick.style.top = `${this.center.y - 30}px`;
    this.container.appendChild(this.stick);
    this.value = { x: 0, y: 0 };
    this._bindEvents();
  }

  _bindEvents() {
    const move = (e) => {
      e.preventDefault();
      const rect = this.container.getBoundingClientRect();
      const clientX = e.touches ? e.touches[0].clientX : e.clientX;
      const clientY = e.touches ? e.touches[0].clientY : e.clientY;
      const dx = clientX - rect.left - this.center.x;
      const dy = clientY - rect.top - this.center.y;
      const distance = Math.min(Math.hypot(dx, dy), this.radius);
      const angle = Math.atan2(dy, dx);
      const x = Math.cos(angle) * distance;
      const y = Math.sin(angle) * distance;
      this.stick.style.left = `${this.center.x + x - 30}px`;
      this.stick.style.top = `${this.center.y + y - 30}px`;
      // Normalize to -1 .. 1 range
      this.value.x = x / this.radius;
      this.value.y = y / this.radius;
    };
    const end = (e) => {
      e.preventDefault();
      this.stick.style.left = `${this.center.x - 30}px`;
      this.stick.style.top = `${this.center.y - 30}px`;
      this.value.x = 0;
      this.value.y = 0;
    };
    this.container.addEventListener('mousedown', (e) => {
      move(e);
      const moveListener = (ev) => move(ev);
      const upListener = (ev) => { end(ev); window.removeEventListener('mousemove', moveListener); window.removeEventListener('mouseup', upListener); };
      window.addEventListener('mousemove', moveListener);
      window.addEventListener('mouseup', upListener);
    });
    this.container.addEventListener('touchstart', (e) => move(e), { passive: false });
    this.container.addEventListener('touchmove', (e) => move(e), { passive: false });
    this.container.addEventListener('touchend', (e) => end(e), { passive: false });
  }

  getDirection() { return { x: this.value.x, y: this.value.y }; }
}

// Export as global – simple for this prototype
globalThis.Joystick = Joystick;