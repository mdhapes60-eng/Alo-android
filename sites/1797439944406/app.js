// Ludo‑style board demo (40 cells, single red token)
document.addEventListener('DOMContentLoaded', () => {
    const board = document.querySelector('.board');
    const rollBtn = document.getElementById('rollBtn');
    const resetBtn = document.getElementById('resetBtn');
    const startBtn = document.getElementById('startBtn');
    const diceResult = document.getElementById('diceResult');
    const statusMsg = document.getElementById('statusMsg');
    const gameSection = document.getElementById('game-section');

    const TOTAL_CELLS = 40;
    let tokenPos = -1; // -1 means token not on board yet
    const token = document.createElement('div');
    token.className = 'token red';

    // Build cells
    for (let i = 0; i < TOTAL_CELLS; i++) {
        const cell = document.createElement('div');
        cell.className = 'cell';
        cell.dataset.index = i;
        cell.textContent = i;
        board.appendChild(cell);
    }

    // Helper: place token at a given index
    function placeToken(index) {
        const target = board.querySelector(`.cell[data-index='${index}']`);
        if (!target) return;
        // Remove from previous parent if any
        token.remove();
        target.appendChild(token);
    }

    // Roll dice handler
    function rollDice() {
        const roll = Math.floor(Math.random() * 6) + 1; // 1‑6
        diceResult.textContent = roll;
        statusMsg.textContent = `You rolled a ${roll}.`;
        if (tokenPos === -1) {
            // First entry onto the board requires a 6
            if (roll === 6) {
                tokenPos = 0;
                placeToken(tokenPos);
                statusMsg.textContent = 'Great! Token entered the board.';
            } else {
                statusMsg.textContent = 'Roll a 6 to bring the token onto the board.';
            }
            return;
        }
        // Animate movement step by step
        let steps = roll;
        const moveOne = () => {
            if (steps === 0) return;
            tokenPos = (tokenPos + 1) % TOTAL_CELLS;
            placeToken(tokenPos);
            steps--;
            setTimeout(moveOne, 300);
        };
        moveOne();
    }

    // Reset handler
    function resetGame() {
        tokenPos = -1;
        token.remove();
        diceResult.textContent = '–';
        statusMsg.textContent = 'Game reset. Roll a 6 to start.';
    }

    // Start button – show game UI
    startBtn.addEventListener('click', () => {
        gameSection.classList.remove('hidden');
        startBtn.parentElement.scrollIntoView({behavior: 'smooth'});
    });

    rollBtn.addEventListener('click', rollDice);
    resetBtn.addEventListener('click', resetGame);

    // Initialize board with token hidden
    resetGame();
});