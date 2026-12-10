"use strict";
const personas = document.getElementById("personas");
if (personas) {
  for (const boton of document.querySelectorAll("[data-personas]")) {
    boton.addEventListener("click", () => {
      if (!Number.isSafeInteger(personas.valueAsNumber) || personas.valueAsNumber < 1) personas.value = "1";
      else if (boton.dataset.personas === "1") personas.stepUp();
      else personas.stepDown();
      personas.dispatchEvent(new Event("input", {bubbles: true}));
    });
  }
}
