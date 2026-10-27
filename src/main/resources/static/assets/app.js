"use strict";
const $ = (selector) => document.querySelector(selector);
const csrfToken = $('meta[name="_csrf"]')?.content;
const csrfHeader = $('meta[name="_csrf_header"]')?.content;
function errorText(error) { return error.message || "Something went wrong. Please try again."; }
function showError(selector,error) { const el=$(selector); el.textContent=errorText(error);el.hidden=false; }
async function api(path,options={}) {
 const response=await fetch(path,{credentials:"same-origin",...options,headers:{"Content-Type":"application/json",...(csrfHeader?{[csrfHeader]:csrfToken}:{}),...options.headers}});
 if(response.status===401 && document.body.dataset.page!=="login"){window.location.assign("/login?expired=1");throw new Error("Your session expired. Please sign in again.");}
 if(!response.ok){let body;try{body=await response.json();}catch{body={};}throw new Error(body.detail || (response.status===429?"Too many requests. Please wait a minute.":"We couldn't complete the request. Please try again."));}
 return response.status===204?null:response.json();
}
function busy(button,loading){button.disabled=loading;button.setAttribute("aria-busy",String(loading));}
function text(tag,value,className){const el=document.createElement(tag);el.textContent=String(value);if(className)el.className=className;return el;}
function toast(message){const el=$("#toast");el.textContent=message;el.hidden=false;setTimeout(()=>el.hidden=true,2500);}
if(document.body.dataset.page==="login"){
 if(new URLSearchParams(window.location.search).has("expired"))showError("#login-error",new Error("Your session expired. Please sign in again."));
 $("#login-form").addEventListener("submit",async event=>{event.preventDefault();$("#login-error").hidden=true;const button=event.target.querySelector("button");busy(button,true);try{await api("/api/auth/login",{method:"POST",body:JSON.stringify(Object.fromEntries(new FormData(event.target)))});window.location.assign("/app");}catch(error){showError("#login-error",error);}finally{busy(button,false);}});
}
if(document.body.dataset.page==="app"){
 let page=0, selected=null,items=[],total=0,statsRequest=0;const pageSize=8;
 const isoDate=d=>d.toISOString().slice(0,10);const today=new Date();const start=new Date(today);start.setUTCDate(start.getUTCDate()-6);$("#from-date").value=isoDate(start);$("#to-date").value=isoDate(today);
 const status=link=>!link.active?"Inactive":link.expiresAt&&new Date(link.expiresAt)<=new Date()?"Expired":"Active";
 async function loadLinks(preferred){
  $("#page-error").hidden=true;
  try{const data=await api(`/api/links?page=${page}&size=${pageSize}`);items=data.items;total=data.total;$("#link-count").textContent=total;$("#empty-state").hidden=total!==0;$(".links-table").hidden=items.length===0;$("#page-label").textContent=total?`${page*pageSize+1}–${page*pageSize+items.length} of ${total} links`:"No links yet";$("#previous-page").disabled=page===0;$("#next-page").disabled=(page+1)*pageSize>=total;selected=items.find(link=>link.id===(preferred||selected?.id))||items[0]||null;renderLinks();await loadStats();}catch(error){showError("#page-error",error);$("#page-label").textContent="Links could not be loaded";}
 }
 function renderLinks(){
  const body=$("#links-body");body.replaceChildren();
  items.forEach(link=>{const row=document.createElement("tr");if(link.id===selected?.id)row.className="selected";const main=document.createElement("td"),title=text("button",link.name,"link-title");title.type="button";title.setAttribute("aria-pressed",String(link.id===selected?.id));title.addEventListener("click",()=>{selected=link;renderLinks();loadStats();});main.append(title);const short=text("div","","short-link-row"),anchor=text("a",new URL(link.shortUrl).host+"/"+link.code);anchor.href=link.shortUrl;anchor.target="_blank";anchor.rel="noopener noreferrer";anchor.setAttribute("aria-label",`Open ${link.name} in a new tab`);const copy=text("button","Copy","copy-button");copy.type="button";copy.setAttribute("aria-label",`Copy ${link.name} short URL`);copy.addEventListener("click",async()=>{try{await navigator.clipboard.writeText(link.shortUrl);toast("Short URL copied");}catch{toast("Copy unavailable. Select the short URL to copy it.");}});short.append(anchor,copy);main.append(short);const campaign=document.createElement("td");campaign.append(text("div",link.utmCampaign,"campaign-value"),text("div",`${link.utmSource} / ${link.utmMedium}`,"source-value"));const clicks=text("td",Number(link.clicks).toLocaleString(),"number");const state=status(link),stateCell=document.createElement("td");stateCell.append(text("span",state,`badge ${state.toLowerCase()}`));row.append(main,campaign,clicks,stateCell);body.append(row);});
 }
 async function loadStats(){
  const requestId=++statsRequest;
  $("#activity-total").textContent=selected?"…":"—";$("#daily-counts").replaceChildren();drawChart([],selected?"Loading click activity…":"Select a link to see its activity");
  $("#stats-error").hidden=true;$("#deactivate").disabled=!selected||status(selected)!=="Active";$("#selected-link").textContent=selected?selected.name:"Choose a link above.";$("#link-state-note").textContent=selected?(status(selected)==="Active"?"Only successful link visits count. Repeat visits count separately.":"This link no longer redirects. Its past activity is kept."):"Create a link to begin.";
  if(!selected){drawChart([]);$("#activity-total").textContent="—";$("#daily-counts").replaceChildren();return;}
  const from=$("#from-date").value,toDay=$("#to-date").value;const to=new Date(toDay+"T00:00:00Z");to.setUTCDate(to.getUTCDate()+1);const id=selected.id;
  try{const stats=await api(`/api/links/${id}/stats?from=${encodeURIComponent(from)}&to=${isoDate(to)}`);if(requestId!==statsRequest)return;$("#activity-total").replaceChildren(document.createTextNode(stats.total.toLocaleString()),text("small","clicks in this period"));drawChart(stats.days);const body=$("#daily-counts");body.replaceChildren();stats.days.forEach(day=>{const row=document.createElement("tr");row.append(text("td",day.date),text("td",day.clicks));body.append(row);});}catch(error){if(requestId!==statsRequest)return;$("#activity-total").textContent="—";drawChart([],"Click activity unavailable. Try Refresh.");showError("#stats-error",error);}
 }
 function drawChart(days,message="Select a link to see its activity"){
  const svg=$("#click-chart");svg.replaceChildren();svg.setAttribute("aria-label",days.length?`Daily clicks: ${days.map(d=>`${d.date}: ${d.clicks}`).join(", ")}`:message);const ns="http://www.w3.org/2000/svg";const add=(tag,attrs,value)=>{const e=document.createElementNS(ns,tag);Object.entries(attrs).forEach(([key,val])=>e.setAttribute(key,String(val)));if(value!==undefined)e.textContent=value;svg.append(e);return e;};const peak=Math.max(1,...days.map(d=>d.clicks));const max=Math.max(4,Math.ceil(peak/4)*4),left=29,right=630,top=15,bottom=145;
  for(let i=0;i<=4;i++){const y=bottom-(bottom-top)*i/4;add("line",{x1:left,y1:y,x2:right,y2:y,stroke:"#e7edf5","stroke-width":1});add("text",{x:20,y:y+4,"text-anchor":"end",fill:"#63758c","font-size":10},Math.round(max*i/4));}
  if(!days.length){add("text",{x:330,y:83,"text-anchor":"middle",fill:"#63758c","font-size":13},message);return;}
  const step=(right-left)/days.length;days.forEach((day,index)=>{const height=day.clicks/max*(bottom-top),x=left+step*index+step*.2;const rect=add("rect",{x,y:bottom-Math.max(height,2),width:step*.6,height:Math.max(height,2),rx:3,fill:day.clicks?"#275bd8":"#dce4ee"});const title=document.createElementNS(ns,"title");title.textContent=`${day.date}: ${day.clicks} clicks`;rect.append(title);if(days.length<=10||index%Math.ceil(days.length/7)===0)add("text",{x:x+step*.3,y:168,"text-anchor":"middle",fill:"#63758c","font-size":10},day.date.slice(5).replace("-","/"));});
 }
 $("#create-form").addEventListener("submit",async event=>{event.preventDefault();$("#create-error").hidden=true;$("#create-success").hidden=true;const button=event.target.querySelector("button[type=submit]");busy(button,true);try{const values=Object.fromEntries(new FormData(event.target));values.expiresAt=values.expiresAt?new Date(values.expiresAt).toISOString():null;const link=await api("/api/links",{method:"POST",body:JSON.stringify(values)});event.target.reset();page=0;await loadLinks(link.id);$("#create-success").textContent="Link created. Copy its short URL from the list.";$("#create-success").hidden=false;toast("Tracked link created");}catch(error){showError("#create-error",error);}finally{busy(button,false);}});
 $("#range-form").addEventListener("submit",event=>{event.preventDefault();loadStats();});$("#refresh").addEventListener("click",()=>loadLinks());$("#previous-page").addEventListener("click",()=>{if(page>0){page--;loadLinks();}});$("#next-page").addEventListener("click",()=>{page++;loadLinks();});$("#empty-create").addEventListener("click",()=>$("#link-name").focus());
 $("#deactivate").addEventListener("click",()=>$("#deactivate-dialog").showModal());$("#cancel-deactivate").addEventListener("click",()=>$("#deactivate-dialog").close());$("#confirm-deactivate").addEventListener("click",async()=>{const button=$("#confirm-deactivate");busy(button,true);try{await api(`/api/links/${selected.id}`,{method:"PATCH",body:JSON.stringify({active:false})});$("#deactivate-dialog").close();await loadLinks();toast("Link deactivated. Changes can take up to 5 seconds.");}catch(error){$("#deactivate-dialog").close();showError("#page-error",error);}finally{busy(button,false);}});
 $("#logout").addEventListener("click",async()=>{try{await api("/api/auth/logout",{method:"POST"});window.location.assign("/login");}catch(error){showError("#page-error",error);}});
 api("/api/auth/me").then(account=>$("#account-email").textContent=account.email).catch(error=>showError("#page-error",error));loadLinks();
}
