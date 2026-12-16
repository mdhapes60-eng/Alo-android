// app.js – Handles dynamic Bangla caption generation

/**
 * Array of caption objects. Each object contains a Bengali sentence and an emoji.
 * Feel free to extend or modify this list – the UI will pick a random entry each time.
 */
const captions = [
    { text: "সুখের মুহূর্তে 🌟", emoji: "🌞" },
    { text: "বন্ধুত্বের বন্ধন 👫", emoji: "🤝" },
    { text: "প্রতিদিন নতুন স্বপ্ন ✨", emoji: "💭" },
    { text: "ভালোবাসা সব জায়গায় 💖", emoji: "❤️" },
    { text: "যাত্রা শুরু হোক 🚀", emoji: "🛫" },
    { text: "আনন্দের ঢেউ 🌊", emoji: "😊" },
    { text: "কফি ও কোড ☕️", emoji: "💻" },
    { text: "সন্ধ্যার নীরবতা 🌙", emoji: "🌌" },
    { text: "উদ্যমের উড়ান 🦅", emoji: "🪁" },
    { text: "মিষ্টি স্মৃতি 🍭", emoji: "🍬" }
];

/**
 * Returns a random caption object from the `captions` array.
 */
function getRandomCaption() {
    const index = Math.floor(Math.random() * captions.length);
    return captions[index];
}

/**
 * Renders the selected caption inside the #dynamic-caption element.
 * The element receives a small inner structure for better styling and
 * accessibility (aria-live is already set on the container).
 */
function renderCaption() {
    const container = document.getElementById('dynamic-caption');
    if (!container) return;
    const { text, emoji } = getRandomCaption();
    // Clear previous content
    container.innerHTML = '';
    // Build DOM elements
    const emojiSpan = document.createElement('span');
    emojiSpan.setAttribute('role', 'img');
    emojiSpan.setAttribute('aria-label', 'emoji');
    emojiSpan.textContent = emoji;
    const textDiv = document.createElement('div');
    textDiv.className = 'caption-text';
    textDiv.textContent = text;
    // Append to container
    container.appendChild(emojiSpan);
    container.appendChild(textDiv);
}

/**
 * Initializes event listeners and shows the first random caption on page load.
 */
function initApp() {
    // Render initial caption
    renderCaption();
    // Hook up the button that lets the user request a new caption without reload
    const btn = document.getElementById('new-caption-btn');
    if (btn) {
        btn.addEventListener('click', (e) => {
            e.preventDefault();
            renderCaption();
        });
    }
}

// Run the init when the DOM is ready
if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initApp);
} else {
    initApp();
}
