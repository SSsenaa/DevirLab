
{
/* ---------- Ortak form davranışı: sekmeler, şifre göster, sunucu mesajları, doğrulama ---------- */
const $ = s => document.querySelector(s);
const tabs = [...document.querySelectorAll("[role=tab]")];
function pick(id, focus){
  tabs.forEach(t=>{ const on = t.id===id; t.setAttribute("aria-selected", on); t.tabIndex = on?0:-1;
    document.getElementById(t.getAttribute("aria-controls")).hidden = !on; if(on && focus) t.focus(); });
}
tabs.forEach(t=>{
  t.addEventListener("click", ()=>pick(t.id));
  t.addEventListener("keydown", e=>{ if(!["ArrowLeft","ArrowRight","ArrowUp","ArrowDown"].includes(e.key)) return; e.preventDefault(); pick(tabs[(tabs.indexOf(t)+1)%2].id, true); });
});
document.querySelectorAll("[data-go]").forEach(b=>b.addEventListener("click",()=>{ pick(b.dataset.go); document.querySelector("#"+document.getElementById(b.dataset.go).getAttribute("aria-controls")+" input").focus(); }));
document.querySelectorAll(".peek").forEach(b=>b.addEventListener("click",()=>{
  const i = document.getElementById(b.getAttribute("aria-controls")); const show = i.type==="password";
  i.type = show?"text":"password"; b.textContent = show?"Gizle":"Göster"; b.setAttribute("aria-pressed", show);
}));

const advisor = document.querySelector('[value="ACADEMIC_ADVISOR"]');
function updateTitle() {
  $("#academicTitleField").hidden = !advisor.checked;
  $("#academicTitle").disabled = !advisor.checked;
}
document.querySelectorAll('[name="role"]').forEach(input => input.addEventListener("change", updateTitle));
window.addEventListener("pageshow", updateTitle);
updateTitle();

const adu = v => /^[^\s@]+@([a-z0-9-]+\.)*adu\.edu\.tr$/i.test(v.trim());
const mark = (w, bad) => { w.classList.toggle("bad", bad); const i = w.querySelector("input"); if (i && i.type!=="radio") i.setAttribute("aria-invalid", bad); return bad; };

function check(f){
  let first = null; const fail = w => { if(!first) first = w.querySelector("input"); };
  if (f.id==="f-login"){
    if (mark($("#fl-mail"), !adu($("#l-mail").value))) fail($("#fl-mail"));
    if (mark($("#fl-pass"), !$("#l-pass").value)) fail($("#fl-pass"));
  } else {
    if (mark($("#fr-name"), !$("#r-name").value.trim())) fail($("#fr-name"));
    if (mark($("#fr-mail"), !adu($("#r-mail").value))) fail($("#fr-mail"));
    if (mark($("#fr-role"), !f.querySelector("[name=role]:checked"))) fail($("#fr-role"));
    if (mark($("#fr-pass"), $("#r-pass").value.length<8)) fail($("#fr-pass"));
    const confirm = $("#confirmPassword");
    if (mark($("#fr-confirm"), !confirm.value || confirm.value !== $("#r-pass").value)) fail($("#fr-confirm"));
  }
  if (first) first.focus();
  return !first;
}
document.querySelectorAll("form").forEach(f=>{
  f.addEventListener("submit", e=>{
    if (!check(f)) { e.preventDefault(); return; }
    if (window.devirOnOk) window.devirOnOk(f);
    f.querySelector(".go").disabled = true;
  });
  f.addEventListener("input", e=>{ const w = e.target.closest(".field,.fs"); if (w && w.classList.contains("bad")) mark(w,false); });
});
}

{
const $ = s => document.querySelector(s);
/* borudan akan notlar (örnek içerik) */
const bits = ["Firebase'den Spring Boot'a geçtik","SMTP ayarına dikkat","Veritabanını ilk hafta tasarla","API hazır, arayüz bekliyor","Ucuz sensör yanıltıyor","README'de devam notları","Öğretmenlerle haftalık test","Bildirim modülü yarım kaldı"];
const chips = bits.map(b=>`<span>${b}</span>`).join("");
$("#flow").innerHTML = chips + chips;

/* şişe seviyesi: doğru doldurulan her alan sıvıyı yükseltir */
const adu = v => /^[^\s@]+@([a-z0-9-]+\.)*adu\.edu\.tr$/i.test(v.trim());
const steps = {
  "p-login":[()=>adu($("#l-mail").value),()=>$("#l-pass").value.length>0],
  "p-reg":[()=>!!$("#r-name").value.trim(),()=>adu($("#r-mail").value),()=>!!document.querySelector("[name=role]:checked"),()=>$("#r-pass").value.length>=8,()=>!!$("#confirmPassword").value && $("#confirmPassword").value === $("#r-pass").value]
};
const liquid = $("#liquid"), reduce = matchMedia("(prefers-reduced-motion: reduce)").matches;
let last = 0;
const active = () => $("#p-login").hidden ? "p-reg" : "p-login";
function drawMarks(){
  const n = steps[active()].length;
  $("#marks").innerHTML = steps[active()].map((_,i)=>`<i style="bottom:${Math.round((i+1)/(n+1)*88)}%"></i>`).join("") + `<i style="bottom:88%"></i>`;
}
function bubbles(k){
  if (reduce) return;
  for (let i=0;i<k;i++){ const b=document.createElement("span"); b.className="bub";
    b.style.left=(8+Math.random()*84)+"%"; b.style.animationDelay=(Math.random()*.6)+"s";
    const w=8+Math.random()*12; b.style.width=b.style.height=w+"px"; liquid.append(b); setTimeout(()=>b.remove(),2600); }
}
function level(full){
  const s = steps[active()], n = s.length, done = s.filter(f=>f()).length;
  const pct = full ? 104 : Math.round(50 + done/(n+1)*38);
  liquid.style.height = `calc(${pct}% + 90px)`;
  liquid.classList.toggle("empty", false);
  liquid.classList.toggle("full", !!full);
  if (pct > last && last) bubbles(full?20:7);
  last = pct;
}
document.addEventListener("input", ()=>level());
document.querySelectorAll("[role=tab],[data-go]").forEach(b=>b.addEventListener("click",()=>{ last=0; drawMarks(); level(); }));

drawMarks(); level();
setInterval(()=>{ if (!reduce && !document.hidden) bubbles(1); }, 1400);

/* ---------- başlık kelime kelime zıplar ---------- */
const h1 = $("#h1"); const words = h1.textContent.trim().split(/\s+/);
h1.setAttribute("aria-label", h1.textContent.trim());
h1.innerHTML = words.map((w,i)=>`<span class="w" aria-hidden="true" style="--i:${i}">${w}</span>`).join(" ");

/* ---------- şişenin yüzü ---------- */
const face = $("#face"), eyes = [...face.querySelectorAll(".eye i")], erl = $(".erl");
let look = null;
function aim(x, y){
  eyes.forEach(p=>{ const r = p.parentElement.getBoundingClientRect(); const cx = r.left+r.width/2, cy = r.top+r.height/2;
    const a = Math.atan2(y-cy, x-cx), d = Math.min(8, Math.hypot(x-cx,y-cy)/18);
    p.style.setProperty("--x", (Math.cos(a)*d).toFixed(1)+"px"); p.style.setProperty("--y", (Math.sin(a)*d).toFixed(1)+"px"); });
}
document.addEventListener("pointermove", e=>{ if (!look) aim(e.clientX, e.clientY); });
function caret(i){ const r = i.getBoundingClientRect(); aim(r.left + Math.min(14 + i.value.length*8.6, r.width-20), r.top + r.height/2); }
const mood = (...m) => { face.className = "face " + m.join(" "); };
document.addEventListener("focusin", e=>{
  const i = e.target; if (!i.matches("input")) return;
  look = i;
  if (i.autocomplete.endsWith("password")) mood(i.type==="password" ? "shy" : "shy spy"); else { mood(); caret(i); }
});
document.addEventListener("focusout", e=>{ if (e.relatedTarget && e.relatedTarget.classList.contains("peek")) return; look = null; setTimeout(()=>{ if(!look) mood(); }, 50); });
document.addEventListener("input", e=>{
  const i = e.target; if (!i.matches("input") || i.type==="radio") return;
  if (!i.autocomplete.endsWith("password")){ mood("ooh"); caret(i); clearTimeout(i._t); i._t = setTimeout(()=>{ if(look===i && face.classList.contains("ooh")) mood(); }, 450); }
  if (!reduce){ const b=document.createElement("span"); b.className="bub"; b.style.left=(10+Math.random()*80)+"%"; const w=6+Math.random()*8; b.style.width=b.style.height=w+"px"; liquid.append(b); setTimeout(()=>b.remove(),1900); }
});
document.querySelectorAll(".peek").forEach(b=>b.addEventListener("click",()=>{ const i=document.getElementById(b.getAttribute("aria-controls")); mood(i.type==="password"?"shy":"shy spy"); }));
setInterval(()=>{ if (reduce || /shy|happy/.test(face.className)) return; face.classList.add("blink"); setTimeout(()=>face.classList.remove("blink"),140); }, 3600);

/* ---------- hata: sallan, başarı: konfeti ---------- */
document.querySelectorAll("form").forEach(f=>f.addEventListener("submit",()=>setTimeout(()=>{
  if (!f.querySelector(".bad")) return;
  mood("sad"); if (!reduce){ erl.classList.remove("shake"); void erl.offsetWidth; erl.classList.add("shake"); }
  setTimeout(()=>{ if (face.classList.contains("sad")) mood(); }, 1600);
})));
function confetti(){
  if (reduce) return;
  const r = erl.getBoundingClientRect(), x = r.left + r.width/2, y = r.top + 40;
  const v = n => getComputedStyle(document.documentElement).getPropertyValue(n).trim(); const cols = [v("--liq"),v("--liq2"),v("--pri"),"#fff",v("--acc")];
  for (let k=0;k<70;k++){ const c = document.createElement("i"); c.className="cf";
    c.style.left = x+"px"; c.style.top = y+"px"; c.style.background = cols[k%5];
    c.style.setProperty("--dx", ((Math.random()-.5)*720)+"px"); c.style.setProperty("--dy", (-120-Math.random()*260)+"px"); c.style.setProperty("--r", ((Math.random()-.5)*1080)+"deg");
    c.style.animationDelay = (Math.random()*.15)+"s"; document.body.append(c); setTimeout(()=>c.remove(), 2000); }
}
/* ---------- konuşma balonu ---------- */
const bubble = $("#say"); let sayT, idleT, quiet = false;
function talk(txt, kind="", ms=3200){
  bubble.textContent = txt; bubble.className = "say " + kind;
  void bubble.offsetWidth; bubble.classList.add("on");
  clearTimeout(sayT); sayT = setTimeout(()=>bubble.classList.remove("on"), ms);
  clearTimeout(idleT); idleT = setTimeout(()=>{ if(!quiet) talk("Psst... borudaki notlara tıklayabilirsin."); }, 15000);
}
setTimeout(()=>talk("Selam! Bilgileri dök, ben dolayım."), 1300);

/* eski şişe: yeni şişeye bakar, başarıda göz kırpar */
const old = $("#old");
function oldWink(){ old.querySelector(".lid.r").style.opacity = 0; old.querySelectorAll(".op")[1].style.opacity = 0; $("#wink").style.opacity = 1;
  setTimeout(()=>{ old.querySelector(".lid.r").style.opacity = ""; old.querySelectorAll(".op")[1].style.opacity = ""; $("#wink").style.opacity = 0; }, 1400); }

/* alanlara göre yorumlar */
let mailOk = {};
document.querySelectorAll("input[type=email]").forEach(i=>{
  i.addEventListener("focus", ()=>{ if (!i.value) talk("Okul e-postanı yaz, adu.edu.tr ile bitsin."); });
  i.addEventListener("input", ()=>{ const ok = adu(i.value); if (ok && !mailOk[i.id]) talk("Harika, bu tanıdık bir adres!", "yay", 2200); mailOk[i.id] = ok; });
  i.addEventListener("blur", ()=>{ if (i.value && !adu(i.value)) talk("Hmm, bu adres adu.edu.tr ile bitmiyor.", "bad"); });
});
document.querySelectorAll("input[type=password]").forEach(i=>i.addEventListener("focus", ()=>talk("Bakmıyorum, söz!")));
document.querySelectorAll(".peek").forEach(b=>b.addEventListener("click", ()=>{ const i=document.getElementById(b.getAttribute("aria-controls")); talk(i.type==="text" ? "Azıcık baktım ama kimseye söylemem." : "Tamam, gözlerim kapalı!"); }));
$("#r-name").addEventListener("blur", e=>{ const n = e.target.value.trim().split(/\s+/)[0]; if (n && e.target.value.trim().includes(" ")) talk(`Memnun oldum ${n}!`, "yay"); });
document.querySelectorAll("[name=role]").forEach(r=>r.addEventListener("change", ()=>talk(r.value==="STUDENT" ? "Öğrenci! Kıdemlilerin notları seni bekliyor." : "Hocam, hoş geldiniz!", "yay")));
$("#t-reg").addEventListener("click", ()=>talk("Aramıza hoş geldin!"));
$("#t-login").addEventListener("click", ()=>talk("Tekrar hoş geldin!"));
document.querySelectorAll("form").forEach(f=>f.addEventListener("submit", ()=>setTimeout(()=>{
  if (f.querySelector(".bad")) talk("Eyvah, bir şey eksik. Kırmızı yerlere bak.", "bad");
})));

/* şişeye dokununca gıdıklanır */
$(".shoulder").addEventListener("click", ()=>{ if (!reduce){ erl.classList.remove("giggle"); void erl.offsetWidth; erl.classList.add("giggle"); } mood("happy"); talk("Hihi, gıdıklanıyorum!"); bubbles(6); setTimeout(()=>{ if(!look) mood(); }, 900); });

/* borudaki nota tıklayınca şişe okur */
$("#flow").addEventListener("click", e=>{ const c = e.target.closest("span"); if (!c) return; talk(`Kıdemli notu: “${c.textContent}”`, "", 4200); bubbles(4); });

/* kutuya tıklayınca şişeye dökülür */
document.querySelectorAll(".el").forEach(el=>el.addEventListener("click", ()=>{
  talk(el.dataset.say, "", 4200);
  if (reduce){ bubbles(5); return; }
  const a = el.getBoundingClientRect(), t = erl.getBoundingClientRect();
  const cs = getComputedStyle(el); const c = el.cloneNode(true); c.classList.add("fly"); c.removeAttribute("data-say"); c.style.background = cs.backgroundColor; c.style.color = cs.color;
  Object.assign(c.style, {left:a.left+"px", top:a.top+"px", width:a.width+"px", height:a.height+"px", animation:"none"});
  document.body.append(c);
  const dx = t.left + t.width/2 - a.left - a.width/2, dy = t.top + 20 - a.top - a.height/2;
  c.animate([{transform:"translate(0,0) rotate(0) scale(1)"},{transform:`translate(${dx*.55}px,${dy-160}px) rotate(200deg) scale(.8)`,offset:.55},{transform:`translate(${dx}px,${dy}px) rotate(400deg) scale(.15)`,opacity:.3}],{duration:900,easing:"cubic-bezier(.4,0,.6,1)"}).onfinish = ()=>{ c.remove(); bubbles(10); mood("ooh"); setTimeout(()=>{ if(!look) mood(); }, 700); };
}));

window.devirOnOk = f => { level(true); mood("happy"); look = {}; quiet = true; oldWink();
  talk(f.id==="f-reg" ? "Hesabın oluşturuluyor…" : "Bilgilerin kontrol ediliyor…", "yay", 3000);
  setTimeout(confetti, 450); setTimeout(()=>{ look=null; quiet=false; mood(); }, 3200); };
}

window.addEventListener("pageshow", () => document.querySelectorAll(".go").forEach(button => button.disabled = false));
