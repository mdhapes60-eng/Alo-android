// Facebook Stylish Name Generator
// Generates several Unicode‑styled variations of a given name.

const styles = [
  {
    name: "Bold",
    map: {
      a:"𝗮",b:"𝗯",c:"𝗰",d:"𝗱",e:"𝗲",f:"𝗳",g:"𝗴",h:"𝗵",i:"𝗶",j:"𝗷",k:"𝗸",l:"𝗹",m:"𝗺",n:"𝗻",o:"𝗼",p:"𝗽",q:"𝗾",r:"𝗿",s:"𝘀",t:"𝘁",u:"𝘂",v:"𝘃",w:"𝘄",x:"𝘅",y:"𝘆",z:"𝘇",
      A:"𝗔",B:"𝗕",C:"𝗖",D:"𝗗",E:"𝗘",F:"𝗙",G:"𝗚",H:"𝗛",I:"𝗜",J:"𝗝",K:"𝗞",L:"𝗟",M:"𝗠",N:"𝗡",O:"𝗢",P:"𝗣",Q:"𝗤",R:"𝗥",S:"𝗦",T:"𝗧",U:"𝗨",V:"𝗩",W:"𝗪",X:"𝗫",Y:"𝗬",Z:"𝗭"
    }
  },
  {
    name: "Italic",
    map: {
      a:"𝘢",b:"𝘣",c:"𝘤",d:"𝘥",e:"𝘦",f:"𝘧",g:"𝘨",h:"𝘩",i:"𝘪",j:"𝘫",k:"𝘬",l:"𝘭",m:"𝘮",n:"𝘯",o:"𝘰",p:"𝘱",q:"𝘲",r:"𝘳",s:"𝘴",t:"𝘵",u:"𝘶",v:"𝘷",w:"𝘸",x:"𝘹",y:"𝘺",z:"𝘻",
      A:"𝘈",B:"𝘉",C:"𝘊",D:"𝘋",E:"𝘌",F:"𝘍",G:"𝘎",H:"𝘏",I:"𝘐",J:"𝘑",K:"𝘒",L:"𝘓",M:"𝘔",N:"𝘕",O:"𝘖",P:"𝘗",Q:"𝘘",R:"𝘙",S:"𝘚",T:"𝘛",U:"𝘜",V:"𝘝",W:"𝘞",X:"𝘟",Y:"𝘠",Z:"𝘡"
    }
  },
  {
    name: "Cursive",
    map: {
      a:"𝒶",b:"𝒷",c:"𝒸",d:"𝒹",e:"𝑒",f:"𝒻",g:"𝑔",h:"𝒽",i:"𝒾",j:"𝒿",k:"𝓀",l:"𝓁",m:"𝓂",n:"𝓃",o:"𝑜",p:"𝓅",q:"𝓆",r:"𝓇",s:"𝓈",t:"𝓉",u:"𝓊",v:"𝓋",w:"𝓌",x:"𝓍",y:"𝓎",z:"𝓏",
      A:"𝒜",B:"ℬ",C:"𝒞",D:"𝒟",E:"𝒠",F:"ℱ",G:"𝒢",H:"ℋ",I:"𝒾",J:"𝒥",K:"𝒦",L:"𝓁",M:"𝓂",N:"𝓃",O:"𝑜",P:"𝓅",Q:"𝓆",R:"𝓇",S:"𝓈",T:"𝓉",U:"𝓊",V:"𝓋",W:"𝓌",X:"𝓍",Y:"𝓎",Z:"𝓏"
    }
  },
  {
    name: "Small Caps",
    map: {
      a:"ᴀ",b:"ʙ",c:"ᴄ",d:"ᴅ",e:"ᴇ",f:"ꜰ",g:"ɢ",h:"ʜ",i:"ɪ",j:"ᴊ",k:"ᴋ",l:"ʟ",m:"ᴍ",n:"ɴ",o:"ᴏ",p:"ᴘ",q:"ǫ",r:"ʀ",s:"ꜱ",t:"ᴛ",u:"ᴜ",v:"ᴠ",w:"ᴡ",x:"✕",y:"ʏ",z:"ᴢ",
      A:"Ⓐ",B:"Ⓑ",C:"Ⓒ",D:"Ⓓ",E:"Ⓔ",F:"Ⓕ",G:"Ⓖ",H:"Ⓗ",I:"Ⓘ",J:"Ⓙ",K:"Ⓚ",L:"Ⓛ",M:"Ⓜ",N:"Ⓝ",O:"Ⓞ",P:"Ⓟ",Q:"Ⓠ",R:"Ⓡ",S:"Ⓢ",T:"Ⓣ",U:"Ⓤ",V:"Ⓥ",W:"Ⓦ",X:"Ⓧ",Y:"Ⓨ",Z:"Ⓩ"
    }
  }
];

// Transform a plain string using a mapping table.
function transform(text, map) {
  return Array.from(text).map(ch => map[ch] || ch).join("");
}

// Generate all style variations.
function generateVariations(name) {
  return styles.map(s => ({
    style: s.name,
    text: transform(name, s.map)
  })));
}

// UI handling
document.getElementById("generateBtn").addEventListener("click", () => {
  const input = document.getElementById("nameInput");
  const name = input.value.trim();
  const resultsDiv = document.getElementById("results");
  resultsDiv.innerHTML = "";
  if (!name) {
    const err = document.createElement("p");
    err.textContent = "Please enter a name.";
    err.style.color = "red";
    resultsDiv.appendChild(err);
    return;
  }
  const variations = generateVariations(name);
  variations.forEach(v => {
    const card = document.createElement("div");
    card.className = "result-card";

    const textSpan = document.createElement("span");
    textSpan.className = "result-text";
    textSpan.textContent = v.text;
    textSpan.title = v.style + " style";

    const copyBtn = document.createElement("button");
    copyBtn.className = "copy-btn";
    copyBtn.textContent = "Copy";
    copyBtn.addEventListener("click", async () => {
      try {
        await navigator.clipboard.writeText(v.text);
        copyBtn.textContent = "Copied!";
        setTimeout(() => copyBtn.textContent = "Copy", 1500);
      } catch (e) {
        console.error("Copy failed", e);
      }
    });

    card.appendChild(textSpan);
    card.appendChild(copyBtn);
    resultsDiv.appendChild(card);
  });
});

// Allow pressing Enter to generate
document.getElementById("nameInput").addEventListener("keydown", e => {
  if (e.key === "Enter") {
    e.preventDefault();
    document.getElementById("generateBtn").click();
  }
});