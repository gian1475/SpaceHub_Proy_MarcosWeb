(() => {
  const form = document.querySelector("#consulta"),
    select = document.querySelector("#categoria-api");
  const status = document.querySelector("#estado-api"),
    body = document.querySelector("#resultados-api");
  let version = 0;
  let token;
  let pagina = 0;
  const anterior = document.querySelector("#anterior-api"),
    siguiente = document.querySelector("#siguiente-api");
  async function autenticar() {
    const response = await fetch(form.dataset.token, {
      method: "POST",
      headers: { "X-CSRF-TOKEN": form.dataset.csrf },
    });
    if (!response.ok || !response.headers.get("content-type")?.includes("application/json"))
      throw new Error("Tu sesión venció. Vuelve a iniciar sesión.");
    token = (await response.json()).access_token;
  }
  async function get(route) {
    if (!token) await autenticar();
    let response = await fetch(form.dataset.api + route, {
      headers: { Authorization: "Bearer " + token },
    });
    if (response.status === 401) {
      await autenticar();
      response = await fetch(form.dataset.api + route, {
        headers: { Authorization: "Bearer " + token },
      });
    }
    if (!response.ok) throw new Error("No se pudo consultar el catálogo. Intenta de nuevo.");
    return response.json();
  }
  async function cargar(destino = 0) {
    const actual = ++version;
    anterior.disabled = siguiente.disabled = true;
    body.replaceChildren();
    status.textContent = "Consultando…";
    try {
      const datos = await get(
        "espacios?pagina=" +
          destino +
          (select.value ? "&categoriaId=" + encodeURIComponent(select.value) : ""),
      );
      if (actual !== version) return;
      pagina = datos.pagina;
      anterior.disabled = pagina === 0;
      siguiente.disabled = pagina + 1 >= datos.totalPaginas;
      for (const espacio of datos.contenido) {
        const row = document.createElement("tr");
        for (const value of [
          espacio.nombre,
          espacio.distrito,
          new Intl.NumberFormat("es-PE", { style: "currency", currency: espacio.moneda }).format(
            espacio.precioPorHora,
          ),
          espacio.capacidad,
          espacio.estado,
        ]) {
          const cell = document.createElement("td");
          cell.textContent = value;
          row.append(cell);
        }
        body.append(row);
      }
      status.textContent = datos.totalElementos
        ? datos.totalElementos +
          " espacios. Página " +
          (pagina + 1) +
          " de " +
          datos.totalPaginas +
          "."
        : "No hay espacios en esta categoría.";
    } catch (error) {
      if (actual === version) status.textContent = error.message;
    }
  }
  form.addEventListener("submit", (event) => {
    event.preventDefault();
    cargar();
  });
  anterior.addEventListener("click", () => cargar(pagina - 1));
  siguiente.addEventListener("click", () => cargar(pagina + 1));
  (async () => {
    try {
      for (const categoria of await get("categorias"))
        select.add(new Option(categoria.nombre, categoria.id));
      await cargar();
    } catch (error) {
      status.textContent = error.message;
    }
  })();
})();
