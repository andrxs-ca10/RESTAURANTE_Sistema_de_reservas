'use strict';
document.querySelectorAll('[data-mostrar]').forEach(boton=>boton.addEventListener('click',()=>{
  const input=document.getElementById(boton.dataset.mostrar);const visible=input.type==='password';
  input.type=visible?'text':'password';boton.textContent=visible?'Ocultar':'Mostrar';boton.setAttribute('aria-pressed',String(visible));
}));
document.querySelectorAll('form[data-contrasena]').forEach(form=>{
  const clave=form.querySelector('[name=contrasena]');const confirmacion=form.querySelector('[name=confirmacion]');
  const reglas={longitud:v=>[...v].length>=8,mayuscula:v=>/\p{Lu}/u.test(v),minuscula:v=>/\p{Ll}/u.test(v),numero:v=>/\p{Nd}/u.test(v),simbolo:v=>/[^\p{L}\p{N}\s]/u.test(v)};
  function actualizar(){
    let nivel=0;for(const [regla,evalua] of Object.entries(reglas)){const ok=evalua(clave.value);nivel+=Number(ok);form.querySelector(`[data-regla=${regla}]`).classList.toggle('cumple',ok);}
    const bytes=new TextEncoder().encode(clave.value).length;
    clave.setCustomValidity(bytes>72?'La contraseña supera 72 bytes UTF-8.':nivel===5?'':'Completa los cinco requisitos de contraseña.');
    confirmacion.setCustomValidity(confirmacion.value===clave.value?'':'Las contraseñas no coinciden.');
    form.querySelector('meter').value=nivel;form.querySelector('[data-fuerza]').textContent='Seguridad: '+(nivel===5&&bytes<=72?'fuerte':nivel>=3?'media':'débil');
  }
  clave.addEventListener('input',actualizar);confirmacion.addEventListener('input',actualizar);actualizar();
});
document.querySelectorAll('input[type=tel]').forEach(input=>{
  const validar=()=>{
    const normalizado=input.value.replace(/[()\s-]/g,'');
    input.setCustomValidity(input.value.length<=20&&/^\+?[0-9]{7,20}$/.test(normalizado)?'':'Escribe un teléfono válido con al menos siete dígitos.');
  };
  input.addEventListener('input',validar);
});
