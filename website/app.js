(() => {
  const releasePage = "https://github.com/Rusysa/CarmenAR/releases/latest";
  const apiEndpoint = "https://api.github.com/repos/Rusysa/CarmenAR/releases/latest";
  const downloadButton = document.querySelector("#download-button");
  const downloadLabel = document.querySelector("#download-label");
  const releaseStatus = document.querySelector("#release-status");
  const versionLine = document.querySelector("#version-line");

  const showReleaseFallback = (message) => {
    downloadButton.href = releasePage;
    downloadLabel.textContent = "Consultar último release";
    releaseStatus.textContent = message;
    versionLine.textContent = "Abre GitHub para consultar la versión más reciente.";
  };

  fetch(apiEndpoint, {
    headers: { Accept: "application/vnd.github+json" },
    cache: "no-store",
  })
    .then((response) => {
      if (response.status === 404) throw new Error("no-release");
      if (!response.ok) throw new Error("github-unavailable");
      return response.json();
    })
    .then((release) => {
      const apk = release.assets?.find((asset) => asset.name.toLowerCase().endsWith(".apk"));
      const version = release.tag_name || release.name || "Release reciente";
      const date = release.published_at
        ? new Intl.DateTimeFormat("es-MX", { dateStyle: "medium" }).format(new Date(release.published_at))
        : "";

      downloadButton.href = apk?.browser_download_url || release.html_url || releasePage;
      downloadLabel.textContent = apk ? `Descargar APK · ${version}` : `Ver release · ${version}`;
      releaseStatus.textContent = apk
        ? `Versión ${version}${date ? ` · publicada ${date}` : ""}`
        : `Release ${version} disponible; abre GitHub para consultar sus archivos.`;
      versionLine.textContent = apk
        ? `Última publicación: ${version}${date ? ` · ${date}` : ""}.`
        : `Última publicación: ${version}. El APK se consulta en GitHub.`;
    })
    .catch((error) => {
      showReleaseFallback(
        error.message === "no-release"
          ? "Todavía no hay un release publicado. Vuelve a consultar más adelante."
          : "No se pudo consultar GitHub ahora. Puedes abrir la página de releases.",
      );
    });
})();
