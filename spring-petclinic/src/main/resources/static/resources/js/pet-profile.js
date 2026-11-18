document.addEventListener('submit',e=>{const f=e.target.closest('form[data-confirm]');if(f&&!window.confirm(f.dataset.confirm))e.preventDefault();});

const schedule=document.querySelector(".schedule-scroll");if(schedule){const row=schedule.querySelector("tbody tr");if(row)schedule.scrollTop=0;}
