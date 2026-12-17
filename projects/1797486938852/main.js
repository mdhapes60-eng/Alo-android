// Entry point – wiring UI with the Game engine
document.addEventListener('DOMContentLoaded', () => {
  const startScreen = document.getElementById('start-screen');
  const startBtn = document.getElementById('start-btn');
  const canvas = document.getElementById('game-canvas');
  const uiOverlay = document.getElementById('ui-overlay');
  const modeBtn = document.getElementById('mode-btn');

  let game = null;
  let joystick = null;

  function startGame() {
    startScreen.classList.add('hidden');
    uiOverlay.classList.remove('hidden');
    game = new Game(canvas);
    joystick = new Joystick('joystick');
    game.setJoystick(joystick);
    game.start();
  }

  startBtn.addEventListener('click', startGame);

  modeBtn.addEventListener('click', () => {
    if (!game) return;
    game.toggleMode();
    modeBtn.textContent = game.player.mode === 'walk' ? 'Walk' : 'Drive';
  });
});