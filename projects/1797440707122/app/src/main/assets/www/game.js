// Two‑Player Ludo – simple linear track version

const boardSize = 20; // number of cells from start (0) to finish (20)
let positions = [0, 0]; // player 0 and player 1 positions
let currentPlayer = 0; // 0 = Player 1, 1 = Player 2
let gameActive = false;

const boardEl = document.getElementById('board');
const rollBtn = document.getElementById('roll-btn');
const diceDisplay = document.getElementById('dice-display');
const turnIndicator = document.getElementById('turn-indicator');
const resetBtn = document.getElementById('reset-btn');
const startOverlay = document.getElementById('start-overlay');
const startBtn = document.getElementById('start-btn');
const resultOverlay = document.getElementById('result-overlay');
const resultMessage = document.getElementById('result-message');
const restartBtn = document.getElementById('restart-btn');

// ---------------------------------------------------------------------
// UI Construction – create cells once
function createBoard() {
    boardEl.innerHTML = '';
    for (let i = 0; i <= boardSize; i++) {
        const cell = document.createElement('div');
        cell.classList.add('cell');
        cell.dataset.index = i;
        cell.textContent = i;
        if (i === boardSize) cell.classList.add('finish');
        boardEl.appendChild(cell);
    }
}

function renderTokens() {
    // Clear existing tokens
    document.querySelectorAll('.token').forEach(t => t.remove());
    positions.forEach((pos, playerIdx) => {
        if (pos > boardSize) return; // safety
        const cell = boardEl.querySelector(`.cell[data-index='${pos}']`);
        if (!cell) return;
        const token = document.createElement('div');
        token.classList.add('token', playerIdx === 0 ? 'p1' : 'p2');
        token.textContent = playerIdx === 0 ? '1' : '2';
        cell.appendChild(token);
    });
}

function updateTurnIndicator() {
    turnIndicator.textContent = `Player ${currentPlayer + 1}'s turn`;
}

function rollDice() {
    return Math.floor(Math.random() * 6) + 1; // 1‑6
}

function endGame(winnerIdx) {
    gameActive = false;
    resultMessage.textContent = `Player ${winnerIdx + 1} wins! 🎉`;
    resultOverlay.classList.remove('hidden');
}

function handleRoll() {
    if (!gameActive) return;
    const dice = rollDice();
    diceDisplay.textContent = `🎲 ${dice}`;
    // Move current player
    positions[currentPlayer] += dice;
    if (positions[currentPlayer] >= boardSize) {
        positions[currentPlayer] = boardSize; // snap to finish
        renderTokens();
        endGame(currentPlayer);
        return;
    }
    renderTokens();
    // Switch player
    currentPlayer = (currentPlayer + 1) % 2;
    updateTurnIndicator();
}

function resetGame() {
    positions = [0, 0];
    currentPlayer = 0;
    gameActive = false;
    diceDisplay.textContent = '🎲 0';
    renderTokens();
    updateTurnIndicator();
    startOverlay.classList.remove('hidden');
    resultOverlay.classList.add('hidden');
}

// ---------------------------------------------------------------------
// Event listeners
rollBtn.addEventListener('click', handleRoll);
resetBtn.addEventListener('click', resetGame);
startBtn.addEventListener('click', () => {
    gameActive = true;
    startOverlay.classList.add('hidden');
    renderTokens();
    updateTurnIndicator();
});
restartBtn.addEventListener('click', () => {
    resetGame();
    // Immediately start a new game after overlay hides
    setTimeout(() => {
        gameActive = true;
        startOverlay.classList.add('hidden');
        renderTokens();
        updateTurnIndicator();
    }, 300);
});

// Initialisation
createBoard();
renderTokens();
updateTurnIndicator();
