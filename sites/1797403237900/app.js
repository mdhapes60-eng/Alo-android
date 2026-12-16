// app.js – NameDesigner core logic
// ---------------------------------------------------
// Utility data – a modest collection of adjectives & nouns.
// ---------------------------------------------------
const ADJECTIVES = [
    "সুন্দর",
    "আকর্ষণীয়",
    "চমৎকার",
    "মুগ্ধকর",
    "অনন্য",
    "উজ্জ্বল",
    "ঝলমলে",
    "রহস্যময়",
    "সুস্বাদু",
    "শক্তিশালী"
];

const NOUNS = [
    "বিশ্ব",
    "মহাবিশ্ব",
    "রূপান্তর",
    "সৃষ্টি",
    "দ্যুতি",
    "মণি",
    "কল্পনা",
    "প্রভা",
    "সফলতা",
    "স্বপ্ন"
];

/**
 * Random integer between 0 (inclusive) and max (exclusive)
 */
function randInt(max) {
    return Math.floor(Math.random() * max);
}

/**
 * Generate a single name based on requested counts.
 * @param {number} adjCount - number of adjectives (1‑3)
 * @param {number} nounCount - number of nouns (1‑2)
 * @returns {string}
 */
function generateName(adjCount, nounCount) {
    const parts = [];
    for (let i = 0; i < adjCount; i++) {
        parts.push(ADJECTIVES[randInt(ADJECTIVES.length)]);
    }
    for (let i = 0; i < nounCount; i++) {
        parts.push(NOUNS[randInt(NOUNS.length)]);
    }
    // Join with spaces and capitalize first letter of each word
    return parts
        .map(word => word.charAt(0).toUpperCase() + word.slice(1))
        .join(' ');
}

/**
 * Populate result cards.
 */
function showResults(names) {
    const resultsSection = document.getElementById('results');
    const cardList = document.getElementById('cardList');
    cardList.innerHTML = '';
    names.forEach(name => {
        const card = document.createElement('div');
        card.className = 'card';
        const title = document.createElement('h3');
        title.textContent = name;
        const copyBtn = document.createElement('button');
        copyBtn.className = 'btn primary';
        copyBtn.textContent = 'কপি করুন';
        copyBtn.addEventListener('click', () => {
            navigator.clipboard.writeText(name).then(() => {
                copyBtn.textContent = 'কপি করা হল!';
                setTimeout(() => copyBtn.textContent = 'কপি করুন', 1500);
            }).catch(() => alert('ক্লিপবোর্ডে কপি করতে সমস্যা হয়েছে।'));
        });
        card.appendChild(title);
        card.appendChild(copyBtn);
        cardList.appendChild(card);
    });
    resultsSection.hidden = false;
    // Scroll to results smoothly
    resultsSection.scrollIntoView({ behavior: 'smooth' });
}

/**
 * Form submission handler – validates input and generates 10 names.
 */
function handleFormSubmit(event) {
    event.preventDefault();
    const adjInput = document.getElementById('adjectiveCount');
    const nounInput = document.getElementById('nounCount');
    const adjVal = parseInt(adjInput.value, 10);
    const nounVal = parseInt(nounInput.value, 10);

    // Basic validation
    if (isNaN(adjVal) || adjVal < 1 || adjVal > 3) {
        alert('অ্যাডজেকটিভের সংখ্যা ১ থেকে ৩ এর মধ্যে হতে হবে');
        adjInput.focus();
        return;
    }
    if (isNaN(nounVal) || nounVal < 1 || nounVal > 2) {
        alert('নাউনের সংখ্যা ১ থেকে ২ এর মধ্যে হতে হবে');
        nounInput.focus();
        return;
    }
    // Generate 10 distinct (or as distinct as possible) names
    const generated = new Set();
    while (generated.size < 10) {
        generated.add(generateName(adjVal, nounVal));
    }
    showResults(Array.from(generated));
}

/**
 * Reset handler – hides results and clears form.
 */
function handleFormReset(event) {
    const resultsSection = document.getElementById('results');
    resultsSection.hidden = true;
}

/**
 * Re‑generate button – simply triggers a reset of the form so user can input new values.
 */
function handleNewGenerate() {
    document.getElementById('nameForm').reset();
    document.getElementById('results').hidden = true;
    // Scroll back to hero for better UX
    document.querySelector('.hero').scrollIntoView({ behavior: 'smooth' });
}

// ---------------------------------------------------
// Event listeners registration (after DOM is ready)
// ---------------------------------------------------
window.addEventListener('DOMContentLoaded', () => {
    const form = document.getElementById('nameForm');
    form.addEventListener('submit', handleFormSubmit);
    form.addEventListener('reset', handleFormReset);
    document.getElementById('newGenerate').addEventListener('click', handleNewGenerate);
});
