const form = document.querySelector("#search-form");
const input = document.querySelector("#search-input");
const button = document.querySelector("#search-button");
const grid = document.querySelector("#results-grid");
const title = document.querySelector("#results-title");
const summary = document.querySelector("#results-summary");
const statusPill = document.querySelector("#status-pill");
const setupPanel = document.querySelector("#setup-panel");
const suggestions = document.querySelectorAll("[data-query]");

const previewProducts = [
  { sku: "DOG-TOY-001", name: "Heavy Duty Rope", description: "A durable cotton rope for tugging, fetching, and energetic play.", price: 12, stockAmount: 31, petType: "DOG", productType: "TOY" },
  { sku: "CAT-HOME-001", name: "Indoor Window Perch", description: "A padded suction-mounted window bed for indoor cats.", price: 32, stockAmount: 9, petType: "CAT", productType: "HABITAT" },
  { sku: "FISH-HOME-002", name: "Quiet Bubble Filter", description: "A low-noise filter for small and medium fish tanks.", price: 22, stockAmount: 17, petType: "FISH", productType: "HABITAT" },
  { sku: "DOG-HEALTH-002", name: "Dental Sticks", description: "Daily dental chews sized for small dogs and puppies.", price: 13, stockAmount: 28, petType: "DOG", productType: "HEALTH" },
  { sku: "RABBIT-HOME-001", name: "Woven Grass Hideaway", description: "An edible woven shelter for resting rabbits.", price: 25, stockAmount: 11, petType: "RABBIT", productType: "HABITAT" },
  { sku: "HAMSTER-TOY-001", name: "Silent Exercise Wheel", description: "A stable quiet wheel for nighttime hamster exercise.", price: 19, stockAmount: 15, petType: "HAMSTER", productType: "TOY" }
];

const currency = new Intl.NumberFormat("en-US", { style: "currency", currency: "USD" });
let searchReady = false;

form.addEventListener("submit", event => {
  event.preventDefault();
  const query = input.value.trim();
  if (query) search(query);
});

suggestions.forEach(suggestion => suggestion.addEventListener("click", () => {
  input.value = suggestion.dataset.query;
  search(suggestion.dataset.query);
}));

boot();

async function boot() {
  loadingCards();
  try {
    const response = await fetch("/api/status");
    if (!response.ok) throw new Error(`Status ${response.status}`);
    const status = await response.json();
    searchReady = status.searchReady;
    statusPill.textContent = searchReady ? "Semantic search ready" : "Preview mode";
    statusPill.classList.toggle("ready", searchReady);
    setupPanel.hidden = searchReady;
    if (status.databaseEnabled) {
      await loadCatalog();
    } else {
      renderProducts(previewProducts, "Preview catalog");
      summary.textContent = "Sample products · connect Oracle for live search";
    }
  } catch (error) {
    console.error(error);
    statusPill.textContent = "Service unavailable";
    setupPanel.hidden = false;
    showEmpty("The application status endpoint is unavailable.");
  }
}

async function loadCatalog() {
  loadingCards();
  title.textContent = "Pet-store catalog";
  const response = await fetch("/api/products");
  if (!response.ok) throw new Error(`Catalog ${response.status}`);
  renderProducts(await response.json(), "All products");
}

async function search(query) {
  if (!searchReady) {
    setupPanel.hidden = false;
    setupPanel.scrollIntoView({ behavior: "smooth", block: "center" });
    return;
  }
  button.disabled = true;
  button.querySelector("span").textContent = "Searching";
  title.textContent = `Results for “${query}”`;
  summary.textContent = "Comparing vector meaning…";
  loadingCards();
  try {
    const response = await fetch(`/api/search?q=${encodeURIComponent(query)}`);
    if (!response.ok) {
      const body = await response.json().catch(() => ({}));
      throw new Error(body.message || `Search ${response.status}`);
    }
    renderProducts(await response.json(), `Semantic results for “${query}”`);
    document.querySelector("#catalog").scrollIntoView({ behavior: "smooth" });
  } catch (error) {
    console.error(error);
    showEmpty(error.message || "Search is temporarily unavailable.");
    summary.textContent = "Search unavailable";
  } finally {
    button.disabled = false;
    button.querySelector("span").textContent = "Search";
  }
}

function renderProducts(products, label) {
  title.textContent = label;
  summary.textContent = `${products.length} product${products.length === 1 ? "" : "s"}`;
  grid.setAttribute("aria-busy", "false");
  if (!products.length) {
    showEmpty("No close matches yet. Try describing the pet or need differently.");
    return;
  }
  grid.replaceChildren(...products.map(productCard));
}

function productCard(product) {
  const article = document.createElement("article");
  article.className = "product-card";

  const meta = element("div", "product-meta");
  meta.append(element("span", "badge", `${label(product.petType)} · ${label(product.productType)}`));
  meta.append(element("span", "stock", product.stockAmount > 0 ? `${product.stockAmount} in stock` : "Out of stock"));

  const heading = element("h3", "", product.name);
  const description = element("p", "", product.description);
  const footer = element("div", "product-footer");
  footer.append(element("strong", "price", currency.format(product.price)));
  footer.append(element("span", "sku", product.sku));
  article.append(meta, heading, description, footer);
  return article;
}

function loadingCards() {
  grid.setAttribute("aria-busy", "true");
  grid.replaceChildren(...Array.from({ length: 6 }, () => element("div", "product-card skeleton")));
}

function showEmpty(message) {
  grid.setAttribute("aria-busy", "false");
  grid.replaceChildren(element("div", "empty-state", message));
}

function element(tag, className, text) {
  const node = document.createElement(tag);
  if (className) node.className = className;
  if (text !== undefined) node.textContent = text;
  return node;
}

function label(value) {
  return value ? value.charAt(0) + value.slice(1).toLowerCase() : "General";
}
