document.addEventListener('DOMContentLoaded', () => {
  const startScreen = document.getElementById('start-screen');
  const startBtn = document.getElementById('start-btn');
  const gameoverScreen = document.getElementById('gameover-screen');
  const restartBtn = document.getElementById('restart-btn');
  const canvas = document.getElementById('game-canvas');
  const uiOverlay = document.getElementById('ui-overlay');
  const modeBtn = document.getElementById('mode-btn');
  const hornBtn = document.getElementById('horn-btn');

  let game = null;
  let joystick = null;

  function startGame() {
    startScreen.classList.add('hidden');
    gameoverScreen.classList.add('hidden');
    uiOverlay.classList.remove('hidden');
    game = new Game(canvas, () => {
      // On Game Over callback
      uiOverlay.classList.add('hidden');
      gameoverScreen.classList.remove('hidden');
      const finalScoreText = document.getElementById('final-score-text');
      if (finalScoreText && game) {
        finalScoreText.textContent = `আপনার স্কোর: ${game.player.score}`;
      }
    });
    joystick = new Joystick('joystick');
    game.setJoystick(joystick);
    game.start();
  }

  startBtn.addEventListener('click', startGame);
  if (restartBtn) {
    restartBtn.addEventListener('click', startGame);
  }

  modeBtn.addEventListener('click', () => {
    if (!game) return;
    game.toggleMode();
  });

  hornBtn.addEventListener('click', () => {
    if (!game) return;
    game.triggerHorn();
  });
});