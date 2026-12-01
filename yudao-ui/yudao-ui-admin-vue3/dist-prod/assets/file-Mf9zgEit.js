var r=o=>{if(o===0)return"0 B";const t=Math.floor(Math.log(o)/Math.log(1024));return parseFloat((o/Math.pow(1024,t)).toFixed(2))+" "+["B","KB","MB","GB"][t]};export{r as t};
