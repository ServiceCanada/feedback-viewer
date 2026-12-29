// Button downloads use the Run manual data-layer event.
// Send the export path only. Filter query strings can contain comment search text.
function trackAdobeDownload(link, label) {
  if (
    !window.adobeDataLayer ||
    typeof window.adobeDataLayer.push !== "function"
  ) {
    return;
  }
  window.adobeDataLayer.push({
    event: "download",
    userEvent: {
      link: link,
      label: label,
    },
  });
}
