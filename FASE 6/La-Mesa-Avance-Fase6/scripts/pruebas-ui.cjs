// Automatización de navegador, no es backend ni dependencia de ejecución de La Mesa.
process.env.DEBUG='';
const fs=require('node:fs');const path=require('node:path');const crypto=require('node:crypto');
const {chromium}=require(process.env.PLAYWRIGHT_MODULE||'playwright');
const env=Object.fromEntries(fs.readFileSync('.env','utf8').split(/\r?\n/).filter(l=>/^[A-Z_]+=/.test(l)).map(l=>[l.slice(0,l.indexOf('=')),l.slice(l.indexOf('=')+1)]));
const base=process.env.APP_URL||'http://127.0.0.1:18082';
const anchos=[320,390,480,768,1024,1440];const resultados=[];const fallosJs=[];
fs.mkdirSync('tmp/ui',{recursive:true});
function assert(condicion,mensaje){if(!condicion)throw new Error(mensaje);}
(async()=>{
 const browser=await chromium.launch({channel:'chrome',headless:true});
 try{
  const context=await browser.newContext({viewport:{width:1440,height:1000},baseURL:base});const page=await context.newPage();
  page.on('pageerror',e=>fallosJs.push(e.message));
  async function verificarVista(nombre){
   const datos=await page.evaluate(()=>{
    const visible=e=>{const r=e.getBoundingClientRect();const s=getComputedStyle(e);return r.width>0&&r.height>0&&s.visibility!=='hidden'&&r.bottom>0;};
    const controles=[...document.querySelectorAll('input:not([type=hidden]),select,button')].filter(visible);
    return {ancho:innerWidth,contenido:document.documentElement.scrollWidth,
     sinEtiqueta:controles.filter(e=>e.tagName==='INPUT'&&!(e.labels?.length||e.getAttribute('aria-label'))).map(e=>e.id),
     pequenos:controles.filter(e=>{const r=e.getBoundingClientRect();return e.type!=='checkbox'&&(r.height<47.5||r.width<47.5);}).map(e=>e.id||e.textContent.trim())};
   });
   assert(datos.contenido<=datos.ancho+1,'Desbordamiento en '+nombre+' '+datos.ancho);
   assert(!datos.sinEtiqueta.length,'Campos sin etiqueta en '+nombre);
   assert(!datos.pequenos.length,'Controles menores a 48px en '+nombre+': '+datos.pequenos.join(','));
   resultados.push({vista:nombre,...datos});
  }
  for(const width of anchos){await page.setViewportSize({width,height:1000});for(const [ruta,nombre]of [['/','inicio'],['/login','login'],['/registro','registro'],['/recuperar','recuperar']]){
    const r=await page.goto(ruta);assert(r.status()===200,'HTTP de '+ruta);await verificarVista(nombre);
    if(width===390||width===1440)await page.screenshot({path:`tmp/ui/${nombre}-${width}.png`,fullPage:true});
  }}
  await page.goto('/login');await page.keyboard.press('Tab');
  assert(await page.evaluate(()=>document.activeElement.classList.contains('salto')),'El enlace de salto no es accesible mediante teclado');
  await page.goto('/registro');await page.locator('#contrasena').fill(env.DEMO_CLIENTE_PASSWORD);await page.locator('#confirmacion').fill(env.DEMO_CLIENTE_PASSWORD);
  assert(await page.locator('.requisitos .cumple').count()===5,'Checklist no actualiza sus cinco requisitos');
  await page.locator('[data-mostrar=contrasena]').click();assert(await page.locator('#contrasena').getAttribute('type')==='text','Mostrar contraseña no funciona');await page.locator('[data-mostrar=contrasena]').click();
  const email='ui-'+crypto.randomUUID()+'@test.test';
  await page.locator('#nombre').fill('Cliente Prueba Interfaz');await page.locator('#telefono').fill(String(Date.now()));await page.locator('#correo').fill(email);
  await page.getByRole('button',{name:'Registrarme',exact:true}).click();await page.waitForURL('**/login?registro');
  async function login(email,clave,ruta){await page.goto('/login');await page.locator('#username').fill(email);await page.locator('#password').fill(clave);await page.getByRole('button',{name:'Ingresar',exact:true}).click();await page.waitForURL('**'+ruta);}
  await login(email,env.DEMO_CLIENTE_PASSWORD,'/cliente');await page.getByRole('button',{name:'Cerrar sesión',exact:true}).click();await page.waitForURL('**/?salida');
  await page.goto('/recuperar');await page.locator('#correo').fill(email);await page.getByRole('button',{name:'Enviar código',exact:true}).click();await page.waitForURL('**/recuperar/codigo');
  let codigo;for(let intento=0;intento<80&&!codigo;intento++){
    for(const file of fs.readdirSync('.local-mail').filter(n=>n.endsWith('.eml'))){const mensaje=fs.readFileSync(path.join('.local-mail',file),'utf8');if(mensaje.includes('To: '+email+'\n'))codigo=mensaje.match(/Código: ([0-9]{6})/)?.[1];}
    if(!codigo)await new Promise(r=>setTimeout(r,100));
  }
  assert(codigo,'No se generó el correo local explícito');
  for(const width of anchos){await page.setViewportSize({width,height:1000});await verificarVista('codigo');if(width===390||width===1440)await page.screenshot({path:`tmp/ui/codigo-${width}.png`,fullPage:true});}
  await page.locator('#codigo').fill(codigo==='000000'?'999999':'000000');await page.getByRole('button',{name:'Verificar código',exact:true}).click();await page.getByRole('alert').waitFor();
  await page.locator('#codigo').fill(codigo);await page.getByRole('button',{name:'Verificar código',exact:true}).click();await page.waitForURL('**/recuperar/nueva');
  for(const width of anchos){await page.setViewportSize({width,height:1000});await verificarVista('nueva');if(width===390||width===1440)await page.screenshot({path:`tmp/ui/nueva-${width}.png`,fullPage:true});}
  const nueva='Zz9!'+crypto.randomBytes(12).toString('hex');await page.locator('#contrasena').fill(nueva);await page.locator('#confirmacion').fill(nueva);await page.getByRole('button',{name:'Guardar nueva contraseña',exact:true}).click();await page.waitForURL('**/recuperar/listo');
  for(const width of anchos){await page.setViewportSize({width,height:1000});await verificarVista('listo');if(width===390||width===1440)await page.screenshot({path:`tmp/ui/listo-${width}.png`,fullPage:true});}
  await login(email,nueva,'/cliente');
  const csrf=await context.request.post('/logout');assert(csrf.status()===403,'Respuesta HTTP de CSRF incorrecta: '+csrf.status());
  assert((await page.goto('/cliente')).status()===200,'CSRF fallido destruyó sesión');
  assert((await page.goto('/admin')).status()===403,'Acceso de cliente a administración no devuelve 403');
  await page.getByRole('heading',{name:'Acceso no autorizado',exact:true}).waitFor();
  assert((await page.goto('/pagina-inexistente')).status()===404,'Página inexistente no devuelve 404');
  await page.getByRole('heading',{name:'Página no encontrada',exact:true}).waitFor();
  await page.goto('/cliente');await page.getByRole('button',{name:'Cerrar sesión',exact:true}).click();
  for(const [correo,variable,ruta]of [['admin@restaurante.test','DEMO_ADMIN_PASSWORD','/admin'],['recepcion@restaurante.test','DEMO_RECEPCION_PASSWORD','/recepcion'],['ana.torres@correo.test','DEMO_CLIENTE_PASSWORD','/cliente']]){
    await login(correo,env[variable],ruta);await verificarVista('panel-'+ruta.slice(1));await page.getByRole('button',{name:'Cerrar sesión',exact:true}).click();
  }
  assert(!fallosJs.length,'Errores JavaScript en el navegador');
  fs.writeFileSync('tmp/ui/resultados.json',JSON.stringify({checks:resultados,flujoRegistroLoginRecuperacionLogout:'APROBADO',redireccionTresRoles:'APROBADO',csrf:'APROBADO',tecladoSalto:'APROBADO',erroresJs:fallosJs},null,2));
  console.log(JSON.stringify({vistasYAnchos:resultados.length,flujoCompleto:'APROBADO',erroresJs:fallosJs.length}));
 }finally{await browser.close();}
})().catch(e=>{console.error(e.message);process.exitCode=1;});
