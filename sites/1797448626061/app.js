document.addEventListener('DOMContentLoaded',()=>{
  const nameInput=document.getElementById('name-input');
  const generateBtn=document.getElementById('generate-btn');
  const resetBtn=document.getElementById('reset-btn');
  const errorMsg=document.getElementById('error-msg');
  const resultSection=document.querySelector('.result-section');
  const outputDiv=document.getElementById('stylish-output');

  const styles=[
    {class:'style-1',label:'Neon'},
    {class:'style-2',label:'Elegant'},
    {class:'style-3',label:'Gradient'},
    {class:'style-4',label:'Playful'},
    {class:'style-5',label:'Bold'}
  ];

  function clear(){
    errorMsg.textContent='';
    resultSection.classList.add('hidden');
    outputDiv.innerHTML='';
    nameInput.value='';
  }

  generateBtn.addEventListener('click',()=>{
    const name=nameInput.value.trim();
    if(!name){
      errorMsg.textContent='Please enter a name.';
      return;
    }
    errorMsg.textContent='';
    const fragments=styles.map(s=>`<div class="stylish-card ${s.class}" title="${s.label}">${escapeHtml(name)}</div>`).join('');
    outputDiv.innerHTML=fragments;
    resultSection.classList.remove('hidden');
  });

  resetBtn.addEventListener('click',()=>{
    clear();
  });

  function escapeHtml(str){
    return str.replace(/[&<>\"']/g,function(m){
      return {
        '&':'&amp;',
        '<':'&lt;',
        '>':'&gt;',
        '"':'&quot;',
        "'":'&#39;'
      }[m];
    });
  }
});