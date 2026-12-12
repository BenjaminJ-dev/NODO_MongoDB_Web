const $=id=>document.getElementById(id);let products=[],selected=null;const localDemo=location.protocol==='file:';const storageKey='nodo-inventory-products-v1';
const demoProducts=[
 {id:1,name:'AMD Ryzen 7 7800X3D',category:'Procesadores',supplier:'TechDist',stock:12,minimum:5,price:349990},
 {id:2,name:'Intel Core i5-14600K',category:'Procesadores',supplier:'ImportPC',stock:3,minimum:5,price:289990},
 {id:3,name:'NVIDIA GeForce RTX 4070 Super',category:'Tarjetas de video',supplier:'GamerParts',stock:2,minimum:4,price:699990},
 {id:4,name:'NVIDIA GeForce RTX 4060',category:'Tarjetas de video',supplier:'GamerParts',stock:15,minimum:5,price:429990},
 {id:5,name:'AMD Radeon RX 7800 XT',category:'Tarjetas de video',supplier:'TechDist',stock:4,minimum:3,price:549990},
 {id:6,name:'Kingston Fury Beast 32 GB',category:'Memorias RAM',supplier:'TechDist',stock:25,minimum:10,price:59990},
 {id:7,name:'Corsair Vengeance 16 GB',category:'Memorias RAM',supplier:'ImportPC',stock:4,minimum:10,price:34990},
 {id:8,name:'Samsung 990 Pro 2 TB SSD',category:'Almacenamiento',supplier:'TechDist',stock:10,minimum:5,price:159990},
 {id:9,name:'WD Black SN850X 1 TB',category:'Almacenamiento',supplier:'ImportPC',stock:2,minimum:6,price:99990},
 {id:10,name:'Seagate Barracuda 2 TB HDD',category:'Almacenamiento',supplier:'GamerParts',stock:20,minimum:8,price:54990}
];
const money=n=>new Intl.NumberFormat('es-CL',{style:'currency',currency:'CLP',maximumFractionDigits:0}).format(n);
async function load(){ $('connectionLabel').textContent='Actualizando';try{if(localDemo){let saved=localStorage.getItem(storageKey);products=saved?JSON.parse(saved):demoProducts.map(p=>({...p}));if(!saved)localStorage.setItem(storageKey,JSON.stringify(products));$('connectionLabel').textContent='Demo local';}else{let s=await fetch('/api/status');if(!s.ok)throw new Error('No se pudo verificar la conexión con MongoDB');let status=await s.json();let r=await fetch('/api/products');if(!r.ok){let err=await r.json().catch(()=>({}));throw new Error(err.error||'No se pudo consultar MongoDB');}products=await r.json();$('connectionLabel').textContent=status.mode==='mongodb'?`MongoDB conectado · ${status.database}`:'Modo demostración';}$('navProductCount').textContent=products.length;render();}catch(e){$('connectionLabel').textContent='Error de conexión';$('productRows').innerHTML=`<tr><td colspan="7" class="empty">${esc(e.message||'No se pudo cargar el catálogo. Revisa que MongoDB esté iniciado.')}</td></tr>`;}}
function render(){renderMetrics();renderCategories();renderAlerts();renderProducts();renderOrderOptions();}
function renderMetrics(){let critical=products.filter(p=>p.stock<p.minimum),healthy=products.length-critical.length; $('productCount').textContent=products.length;$('criticalCount').textContent=critical.length;$('legendCritical').textContent=critical.length;$('healthyCount').textContent=healthy;$('navAlertCount').textContent=critical.length;$('alertTotal').textContent=critical.length;$('donutTotal').textContent=products.length;$('unitCount').textContent=products.reduce((n,p)=>n+p.stock,0).toLocaleString('es-CL');$('inventoryValue').textContent=money(products.reduce((n,p)=>n+p.stock*p.price,0));let pct=products.length?healthy/products.length*100:0;$('stockDonut').style.background=`conic-gradient(var(--teal) 0 ${pct}%, #e7a64f ${pct}% 100%)`;}
function renderCategories(){let select=$('categorySelect'),old=select.value,cats=[...new Set(products.map(p=>p.category))].sort();select.innerHTML='<option value="">Todas las categorías</option>'+cats.map(c=>`<option value="${esc(c)}">${esc(c)}</option>`).join('');select.value=cats.includes(old)?old:'';let totals=cats.map(c=>{let a=products.filter(p=>p.category===c),stock=a.reduce((n,p)=>n+p.stock,0),min=a.reduce((n,p)=>n+p.minimum,0);return{c,stock,min,critical:a.some(p=>p.stock<p.minimum)}});let max=Math.max(1,...totals.map(x=>x.stock),...totals.map(x=>x.min));$('categoryBars').innerHTML=totals.map(x=>`<div class="category-item"><div><span>${esc(x.c)}</span><b>${x.stock} / ${x.min}</b></div><div class="bar-track"><div class="bar-fill ${x.critical?'has-critical':''}" style="width:${Math.max(5,Math.min(100,x.stock/max*100))}%"></div></div></div>`).join('');}
function renderAlerts(){let list=products.filter(p=>p.stock<p.minimum).sort((a,b)=>a.stock/a.minimum-b.stock/b.minimum);$('alertList').innerHTML=list.length?list.slice(0,4).map(p=>`<div class="alert-row"><span class="alert-bar"></span><span class="alert-product"><b>${esc(p.name)}</b><small>${esc(p.category)} · ${esc(p.supplier)}</small></span><span class="alert-gap">Faltan ${p.minimum-p.stock}</span></div>`).join(''):'<div class="empty-small">Todo el catálogo está dentro del mínimo.</div>';}
function renderProducts(){let term=$('searchInput').value.trim().toLowerCase(),cat=$('categorySelect').value,state=$('stockSelect').value;let shown=products.filter(p=>(!cat||p.category===cat)&&(!state||(state==='critical'?p.stock<p.minimum:p.stock>=p.minimum))&&(!term||`${p.name} ${p.category} ${p.supplier}`.toLowerCase().includes(term)));$('tableSummary').textContent=`Mostrando ${shown.length} de ${products.length} referencias`;$('productRows').innerHTML=shown.length?shown.map(p=>{let critical=p.stock<p.minimum,pct=Math.min(100,p.stock/Math.max(1,p.minimum)*100);return`<tr><td><span class="product-name">${esc(p.name)}</span><span class="sku">SKU ${String(p.id).padStart(4,'0')}</span></td><td class="category">${esc(p.category)}</td><td>${esc(p.supplier)}</td><td class="availability"><span class="availability-line">${p.stock} un.<span class="availability-track"><span class="availability-fill ${critical?'is-critical':''}" style="display:block;width:${pct}%"></span></span></span><span class="min-label">Mínimo ${p.minimum}</span></td><td class="price">${money(p.price)}</td><td><span class="badge ${critical?'':'badge-ok'}">${critical?'Reponer':'En rango'}</span></td><td><button class="order-button" data-order="${p.id}" ${p.stock===0?'disabled':''}>＋ Pedido</button></td></tr>`}).join(''):'<tr><td colspan="7" class="empty">No hay referencias para esta búsqueda.</td></tr>';document.querySelectorAll('[data-order]').forEach(b=>b.addEventListener('click',()=>openOrder(Number(b.dataset.order))));}
function renderOrderOptions(){let sel=$('orderProductSelect'),old=sel.value;sel.innerHTML=products.map(p=>`<option value="${p.id}">${esc(p.name)} · ${p.stock} un.</option>`).join('');if(products.some(p=>String(p.id)===old))sel.value=old;updateOrderProduct();}
function updateOrderProduct(){let id=Number($('orderProductSelect').value);selected=products.find(p=>p.id===id)||null;if(selected){$('orderProductName').textContent=selected.name;$('orderStockInfo').textContent=`Disponible: ${selected.stock} unidades · Mínimo: ${selected.minimum}`;$('quantityInput').max=selected.stock;$('quantityInput').value=1;$('orderMessage').textContent='';}}
function openOrder(productId=null){if(productId){$('productField').hidden=true;$('orderProductSelect').value=productId;}else{$('productField').hidden=false;}updateOrderProduct();$('orderDialog').showModal();}
$('orderForm').addEventListener('submit',async e=>{e.preventDefault();if(!selected)return;let btn=$('submitOrder');btn.disabled=true;$('orderMessage').textContent='';try{let data;if(localDemo){let quantity=Number($('quantityInput').value);if(!Number.isInteger(quantity)||quantity<1)throw new Error('Ingresa una cantidad válida.');if(quantity>selected.stock)throw new Error(`Stock insuficiente. Disponible: ${selected.stock}.`);selected.stock-=quantity;localStorage.setItem(storageKey,JSON.stringify(products));let orderId=Number(localStorage.getItem('nodo-inventory-order-v1')||1001);localStorage.setItem('nodo-inventory-order-v1',String(orderId+1));data={orderId};}else{let r=await fetch('/api/orders',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({customerId:Number($('customerSelect').value),productId:selected.id,quantity:Number($('quantityInput').value)})});data=await r.json();if(!r.ok)throw new Error(data.error||'No se pudo registrar el pedido');}$('orderDialog').close();toast(`Pedido #${data.orderId} registrado · stock actualizado`);await load();}catch(err){$('orderMessage').textContent=err.message;}finally{btn.disabled=false;}});
$('orderProductSelect').addEventListener('change',updateOrderProduct);$('newOrderButton').addEventListener('click',()=>openOrder());$('refreshButton').addEventListener('click',load);$('searchInput').addEventListener('input',renderProducts);$('categorySelect').addEventListener('change',renderProducts);$('stockSelect').addEventListener('change',renderProducts);
document.querySelectorAll('[data-section]').forEach(b=>b.addEventListener('click',()=>{let id=b.dataset.section;document.querySelectorAll('.nav-item').forEach(x=>x.classList.toggle('active',x===b));if(id==='alertas'){$('stockSelect').value='critical';renderProducts();$('productos').scrollIntoView({behavior:'smooth'});}else{if(id==='productos')$('stockSelect').value='';renderProducts();$(id).scrollIntoView({behavior:'smooth'});}}));
function toast(msg){$('toast').textContent=msg;$('toast').classList.add('show');setTimeout(()=>$('toast').classList.remove('show'),2800)}function esc(s){return String(s).replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]))}load();

/* ---- Notas de reposición (CRUD sobre MongoDB) ---- */
let notas=[];
const PRIORIDADES=[['alta','Alta'],['media','Media'],['baja','Baja']];
const ESTADOS=[['pendiente','Pendiente'],['en_proceso','En proceso'],['resuelta','Resuelta']];
const opcionesHtml=(lista,actual)=>lista.map(([v,t])=>`<option value="${v}"${v===actual?' selected':''}>${t}</option>`).join('');
const fechaCorta=iso=>iso?new Date(iso).toLocaleString('es-CL',{dateStyle:'short',timeStyle:'short'}):'—';

async function notasApi(ruta,metodo,cuerpo){
  const r=await fetch('/api/notas'+ruta,{method:metodo,headers:{'Content-Type':'application/json'},body:cuerpo?JSON.stringify(cuerpo):undefined});
  const data=await r.json().catch(()=>({}));
  if(!r.ok)throw new Error(data.error||'No se pudo completar la operación con las notas');
  return data;
}

// READ
async function loadNotas(){
  if(localDemo){$('notaRows').innerHTML='<tr><td colspan="6" class="empty">Las notas requieren el servidor: abre http://localhost:8080</td></tr>';return;}
  try{notas=await notasApi('','GET');renderNotas();}
  catch(e){$('notaRows').innerHTML=`<tr><td colspan="6" class="empty">${esc(e.message)}</td></tr>`;}
}

function renderNotas(){
  $('navNoteCount').textContent=notas.length;
  $('notaResumen').textContent=`${notas.length} ${notas.length===1?'nota':'notas'}`;
  $('notaRows').innerHTML=notas.length?notas.map(n=>`<tr>
    <td><span class="product-name">${esc(n.producto)}</span><span class="sku">${esc(n.sku)}</span></td>
    <td><select class="note-select" data-nota="${esc(n.id)}" data-campo="prioridad">${opcionesHtml(PRIORIDADES,n.prioridad)}</select></td>
    <td><select class="note-select" data-nota="${esc(n.id)}" data-campo="estado">${opcionesHtml(ESTADOS,n.estado)}</select></td>
    <td class="note-comment">${esc(n.comentario)||'—'}</td>
    <td>${fechaCorta(n.actualizadoEn)}</td>
    <td><button class="order-button danger" data-nota-del="${esc(n.id)}">Eliminar</button></td></tr>`).join('')
    :'<tr><td colspan="6" class="empty">Aún no hay notas. Agrega la primera arriba.</td></tr>';
}

function renderNotaOptions(){
  const sel=$('notaProducto'),anterior=sel.value;
  sel.innerHTML=products.map(p=>`<option value="${p.id}">${esc(p.name)}</option>`).join('');
  if(products.some(p=>String(p.id)===anterior))sel.value=anterior;
}

// Cada vez que se renderiza el catálogo, se actualiza también el selector de producto.
const renderBase=render;
render=function(){renderBase();renderNotaOptions();};

// CREATE
$('notaForm').addEventListener('submit',async e=>{
  e.preventDefault();
  if(localDemo){$('notaMensaje').textContent='Las notas requieren el servidor en http://localhost:8080.';return;}
  const btn=$('notaGuardar');btn.disabled=true;$('notaMensaje').textContent='';
  try{
    await notasApi('','POST',{productoId:Number($('notaProducto').value),prioridad:$('notaPrioridad').value,comentario:$('notaComentario').value});
    $('notaComentario').value='';toast('Nota agregada');await loadNotas();
  }catch(err){$('notaMensaje').textContent=err.message;}
  finally{btn.disabled=false;}
});

// UPDATE (prioridad o estado)
$('notaRows').addEventListener('change',async e=>{
  const s=e.target.closest('[data-nota]');if(!s)return;
  try{await notasApi('/'+s.dataset.nota,'PUT',{[s.dataset.campo]:s.value});toast('Nota actualizada');}
  catch(err){toast(err.message);}
  await loadNotas();
});

// DELETE
$('notaRows').addEventListener('click',async e=>{
  const b=e.target.closest('[data-nota-del]');if(!b)return;
  if(!confirm('¿Eliminar esta nota?'))return;
  try{await notasApi('/'+b.dataset.notaDel,'DELETE');toast('Nota eliminada');await loadNotas();}
  catch(err){toast(err.message);}
});

$('refreshButton').addEventListener('click',loadNotas);
loadNotas();

// Mostrar u ocultar las notas
function mostrarNotas(ver){
  $('notasContenido').hidden=!ver;
  $('toggleNotas').textContent=ver?'Ocultar notas':'Mostrar notas';
  $('toggleNotas').setAttribute('aria-expanded',ver);
}
$('toggleNotas').addEventListener('click',()=>mostrarNotas($('notasContenido').hidden));
// El botón "Notas" del menú también las abre
document.querySelector('.nav-item[data-section="notas"]').addEventListener('click',()=>mostrarNotas(true));
