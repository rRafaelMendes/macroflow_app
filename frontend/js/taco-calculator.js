const globalStatus = document.querySelector("#global-status");
const authPanel = document.querySelector("#auth-panel");
const sessionBar = document.querySelector("#session-bar");
const sessionEmail = document.querySelector("#session-email");
const logoutBtn = document.querySelector("#logout-btn");
const deleteAccountBtn = document.querySelector("#delete-account-btn");
const pageTitle = document.querySelector("#page-title");
const appNavigation = document.querySelector("#app-navigation");
const mobileMenuBtn = document.querySelector("#mobile-menu-btn");
const navigationScrim = document.querySelector("#nav-scrim");
const loginForm = document.querySelector("#login-form");
const registerForm = document.querySelector("#register-form");
const tabButtons = document.querySelectorAll(".tab-btn");
const confirmationDialog = document.querySelector("#confirmation-dialog");
const confirmationForm = document.querySelector("#confirmation-form");
const confirmationTitle = document.querySelector("#confirmation-title");
const confirmationMessage = document.querySelector("#confirmation-message");
const confirmationMatchGroup = document.querySelector("#confirmation-match-group");
const confirmationMatchLabel = document.querySelector("#confirmation-match-label");
const confirmationMatchInput = document.querySelector("#confirmation-match-input");
const confirmationError = document.querySelector("#confirmation-error");
const confirmationCancel = document.querySelector("#confirmation-cancel");
const confirmationSubmit = document.querySelector("#confirmation-submit");
const tabSections = {
  diary: document.querySelector("#tab-diary"),
  taco: document.querySelector("#tab-taco"),
  plans: document.querySelector("#tab-plans"),
  consumption: document.querySelector("#tab-consumption"),
};

// TACO calculator elements
const searchInput = document.querySelector("#food-search");
const clearSearchBtn = document.querySelector("#clear-search-btn");
const resultsList = document.querySelector("#food-results");
const statusMessage = document.querySelector("#status-message");
const selectedSection = document.querySelector("#selected-food");
const selectedName = document.querySelector("#selected-name");
const selectedCategory = document.querySelector("#selected-category");
const gramsInput = document.querySelector("#grams");
const nutritionList = document.querySelector("#nutrition-values");

// Plans elements
const createPlanForm = document.querySelector("#create-plan-form");
const newPlanNameInput = document.querySelector("#new-plan-name");
const plansList = document.querySelector("#plans-list");

// Consumption elements
const consumptionDateInput = document.querySelector("#consumption-date");
const dailyTotalsCard = document.querySelector("#daily-totals-card");
const createConsumptionForm = document.querySelector("#create-consumption-form");
const newConsumptionMealInput = document.querySelector("#new-consumption-meal");
const consumptionList = document.querySelector("#consumption-list");

// Food diary elements
const diarySearchInput = document.querySelector("#diary-search");
const diaryCategoryFilter = document.querySelector("#diary-category-filter");
const diaryPeriodSelect = document.querySelector("#diary-period");
const diaryPageSizeSelect = document.querySelector("#diary-page-size");
const diaryTableBody = document.querySelector("#diary-table-body");
const diarySelectPage = document.querySelector("#diary-select-page");
const diaryEmpty = document.querySelector("#diary-empty");
const diaryPanel = document.querySelector("#diary-panel");
const diaryLoading = document.querySelector("#diary-loading");
const diaryError = document.querySelector("#diary-error");
const diaryErrorMessage = document.querySelector("#diary-error-message");
const diaryRetryBtn = document.querySelector("#diary-retry-btn");
const diaryTableScroll = document.querySelector(".diary-table-scroll");
const diaryPagination = document.querySelector(".diary-pagination");
const diaryResultCount = document.querySelector("#diary-result-count");
const diaryPageIndicator = document.querySelector("#diary-page-indicator");
const diaryPrevPage = document.querySelector("#diary-prev-page");
const diaryNextPage = document.querySelector("#diary-next-page");
const diaryAddBtn = document.querySelector("#diary-add-btn");
const diaryMetricElements = {
  energyKcal: { value: document.querySelector("#diary-total-calories"), change: document.querySelector("#diary-change-calories"), unit: "kcal" },
  carbohydrateG: { value: document.querySelector("#diary-total-carbs"), change: document.querySelector("#diary-change-carbs"), unit: "g" },
  proteinG: { value: document.querySelector("#diary-total-protein"), change: document.querySelector("#diary-change-protein"), unit: "g" },
  lipidsG: { value: document.querySelector("#diary-total-fats"), change: document.querySelector("#diary-change-fats"), unit: "g" },
};

let foods = [];
let selectedFood = null;
let currentAccount = null;
let activeTab = "taco";
let diaryRecords = [];
let diaryPage = 1;
let diaryCurrentRowCount = 0;
let diaryLoadSequence = 0;
const selectedDiaryFoodIds = new Set();
let visibleDiaryFoodIds = [];

const NUTRIENT_KEYS = ["energyKcal", "carbohydrateG", "proteinG", "lipidsG"];

function todayIso() {
  const now = new Date();
  const offsetMs = now.getTimezoneOffset() * 60_000;
  return new Date(now.getTime() - offsetMs).toISOString().slice(0, 10);
}

function setBanner(message, isError = false) {
  if (!message) {
    globalStatus.textContent = "";
    globalStatus.classList.remove("is-error");
    return;
  }
  globalStatus.textContent = message;
  globalStatus.classList.toggle("is-error", isError);
}

let confirmationResolver = null;

function finishConfirmation(confirmed) {
  if (!confirmationDialog.open) return;
  const resolve = confirmationResolver;
  confirmationResolver = null;
  confirmationDialog.close();
  resolve?.(confirmed);
}

function requestConfirmation({ title, message, confirmLabel, requiredText }) {
  return new Promise((resolve) => {
    confirmationTitle.textContent = title;
    confirmationMessage.textContent = message;
    confirmationSubmit.textContent = confirmLabel;
    confirmationMatchGroup.hidden = !requiredText;
    confirmationMatchInput.value = "";
    confirmationMatchInput.dataset.expectedValue = requiredText?.value || "";
    confirmationMatchLabel.textContent = requiredText
      ? `Digite ${requiredText.label} para confirmar:`
      : "";
    confirmationError.textContent = "";
    confirmationError.hidden = true;
    confirmationMatchInput.removeAttribute("aria-invalid");
    confirmationResolver = resolve;
    confirmationDialog.showModal();
    (requiredText ? confirmationMatchInput : confirmationSubmit).focus();
  });
}

confirmationForm.addEventListener("submit", (event) => {
  event.preventDefault();
  const expectedValue = confirmationMatchInput.dataset.expectedValue;
  if (expectedValue && confirmationMatchInput.value !== expectedValue) {
    confirmationError.textContent = "O texto informado não corresponde. Confira e tente novamente.";
    confirmationError.hidden = false;
    confirmationMatchInput.setAttribute("aria-invalid", "true");
    confirmationMatchInput.focus();
    return;
  }
  finishConfirmation(true);
});

confirmationCancel.addEventListener("click", () => finishConfirmation(false));
confirmationDialog.addEventListener("cancel", () => {
  const resolve = confirmationResolver;
  confirmationResolver = null;
  resolve?.(false);
});

function normalizeText(value) {
  return value
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .toLocaleLowerCase("pt-BR");
}

function formatNumber(value, unit) {
  if (value === null || value === undefined || !Number.isFinite(Number(value))) {
    return "N/D";
  }
  const fractionDigits = unit === "kcal" ? 0 : 1;
  const formatted = new Intl.NumberFormat("pt-BR", {
    minimumFractionDigits: fractionDigits,
    maximumFractionDigits: fractionDigits,
    roundingMode: "halfExpand",
  }).format(Number(value));
  return `${formatted} ${unit}`;
}

function formatCount(count, singular, plural) {
  return `${count} ${count === 1 ? singular : plural}`;
}

function formatProportional(per100g, unit, grams) {
  if (per100g === null || per100g === undefined || !Number.isFinite(Number(per100g))) {
    return "N/D";
  }
  return formatNumber((Number(per100g) * grams) / 100, unit);
}

async function apiFetch(url, options = {}) {
  const config = {
    headers: {},
    ...options,
  };
  if (options.body !== undefined) {
    config.headers["Content-Type"] = "application/json";
    config.body = JSON.stringify(options.body);
  }
  const response = await fetch(url, config);
  if (response.status === 204) {
    return null;
  }
  const payload = await response.json().catch(() => null);
  if (!response.ok) {
    throw new Error(payload?.error || `Erro HTTP ${response.status}`);
  }
  return payload;
}

function buildTotalsElement(totals, isConsumption = false) {
  const wrapper = document.createElement("div");
  wrapper.className = isConsumption ? "totals-card totals-consumption" : "totals-card";
  const metrics = [
    ["Energia", formatNumber(totals?.energyKcal, "kcal")],
    ["Proteínas", formatNumber(totals?.proteinG, "g")],
    ["Carboidratos", formatNumber(totals?.carbohydrateG, "g")],
    ["Gorduras", formatNumber(totals?.lipidsG, "g")],
  ];
  for (const [label, value] of metrics) {
    const box = document.createElement("div");
    box.className = "total-metric";
    const span = document.createElement("span");
    const strong = document.createElement("strong");
    span.textContent = label;
    strong.textContent = value;
    box.append(span, strong);
    wrapper.append(box);
  }
  return wrapper;
}

function parseLocalDate(isoDate) {
  const [year, month, day] = String(isoDate).split("-").map(Number);
  return new Date(year, month - 1, day);
}

function dateToIso(date) {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, "0");
  const day = String(date.getDate()).padStart(2, "0");
  return `${year}-${month}-${day}`;
}

function getDiaryPeriodBounds(period, reference = new Date()) {
  const today = parseLocalDate(todayIso());
  const end = new Date(today);
  if (period === "all") return null;
  if (period === "last-7-days") {
    const start = new Date(today);
    start.setDate(start.getDate() - 6);
    return { start, end };
  }
  const start = new Date(reference.getFullYear(), reference.getMonth(), reference.getDate());
  const weekday = (start.getDay() + 6) % 7;
  start.setDate(start.getDate() - weekday);
  end.setTime(start.getTime());
  end.setDate(end.getDate() + 6);
  return { start, end };
}

function getPreviousDiaryPeriodBounds(period) {
  const current = getDiaryPeriodBounds(period);
  if (!current) return null;
  const dayCount = Math.round((current.end - current.start) / 86_400_000) + 1;
  const end = new Date(current.start);
  end.setDate(end.getDate() - 1);
  const start = new Date(end);
  start.setDate(start.getDate() - dayCount + 1);
  return { start, end };
}

function recordsInBounds(records, bounds) {
  if (!bounds) return records;
  const start = dateToIso(bounds.start);
  const end = dateToIso(bounds.end);
  return records.filter((record) => record.consumedOn >= start && record.consumedOn <= end);
}

function aggregateRecordTotals(records) {
  const totals = Object.fromEntries(NUTRIENT_KEYS.map((key) => [key, 0]));
  const missing = new Set();
  for (const record of records) {
    for (const key of NUTRIENT_KEYS) {
      const value = record.totals?.[key];
      if (value === null || value === undefined || !Number.isFinite(Number(value))) {
        missing.add(key);
      } else {
        totals[key] += Number(value);
      }
    }
  }
  for (const key of missing) totals[key] = null;
  return totals;
}

function updateDiarySummary() {
  const period = diaryPeriodSelect.value;
  const currentRecords = recordsInBounds(diaryRecords, getDiaryPeriodBounds(period));
  const previousRecords = recordsInBounds(diaryRecords, getPreviousDiaryPeriodBounds(period));
  const totals = aggregateRecordTotals(currentRecords);
  const previousTotals = previousRecords ? aggregateRecordTotals(previousRecords) : null;

  for (const [key, elements] of Object.entries(diaryMetricElements)) {
    elements.value.textContent = formatNumber(totals[key], elements.unit);
    if (!previousTotals) {
      elements.change.textContent = "No período selecionado";
      continue;
    }
    const previous = previousTotals[key];
    const current = totals[key];
    if (!Number.isFinite(previous) || !Number.isFinite(current) || previous === 0) {
      elements.change.textContent = "Comparação indisponível";
      continue;
    }
    const difference = ((current - previous) / Math.abs(previous)) * 100;
    const sign = difference > 0 ? "+" : "";
    elements.change.textContent = `${sign}${new Intl.NumberFormat("pt-BR", { maximumFractionDigits: 1 }).format(difference)}% em relação ao período anterior`;
  }
}

function populateDiaryCategories() {
  const selectedValue = diaryCategoryFilter.value;
  const categories = [...new Set(diaryRecords.map((record) => record.mealName).filter(Boolean))]
    .sort((a, b) => a.localeCompare(b, "pt-BR"));
  diaryCategoryFilter.replaceChildren(new Option("Todas as refeições", ""));
  for (const category of categories) diaryCategoryFilter.add(new Option(category, category));
  if (categories.includes(selectedValue)) diaryCategoryFilter.value = selectedValue;
}

function flattenDiaryRecords(records) {
  return records.flatMap((record) => {
    if (!record.foods?.length) return [{ record, food: null }];
    return record.foods.map((food) => ({ record, food }));
  });
}

function updateDiarySelectionUI() {
  const checkboxes = [...diaryTableBody.querySelectorAll(".diary-row-select")];
  for (const checkbox of checkboxes) {
    checkbox.checked = selectedDiaryFoodIds.has(checkbox.value);
    checkbox.closest("tr").classList.toggle("is-selected", checkbox.checked);
  }
  const selectableIds = checkboxes.filter((checkbox) => !checkbox.disabled).map((checkbox) => checkbox.value);
  const selectedOnPage = selectableIds.filter((id) => selectedDiaryFoodIds.has(id)).length;
  diarySelectPage.disabled = selectableIds.length === 0;
  diarySelectPage.checked = selectableIds.length > 0 && selectedOnPage === selectableIds.length;
  diarySelectPage.indeterminate = selectedOnPage > 0 && selectedOnPage < selectableIds.length;
  const selectedCount = selectedDiaryFoodIds.size;
  const rowCountText = `${diaryCurrentRowCount} ${diaryCurrentRowCount === 1 ? "item" : "itens"} no diário`;
  diaryResultCount.textContent = selectedCount
    ? `${selectedCount} ${selectedCount === 1 ? "selecionado" : "selecionados"} · ${rowCountText}`
    : rowCountText;
}

function setDiaryLoadingState(state) {
  const isLoading = state === "loading";
  const hasError = state === "error";
  const hasRows = state === "ready" && diaryCurrentRowCount > 0;
  diaryPanel.setAttribute("aria-busy", String(isLoading));
  diaryLoading.hidden = !isLoading;
  diaryError.hidden = !hasError;
  diaryTableScroll.hidden = !hasRows;
  diaryPagination.hidden = !hasRows;
  diaryEmpty.hidden = state !== "empty";
  for (const control of [diarySearchInput, diaryCategoryFilter, diaryPeriodSelect, diaryPageSizeSelect]) {
    control.disabled = isLoading;
  }
  if (isLoading || hasError) diarySelectPage.disabled = true;
}

function clearDiarySelection() {
  selectedDiaryFoodIds.clear();
}

function buildDiaryRows() {
  const periodRecords = recordsInBounds(diaryRecords, getDiaryPeriodBounds(diaryPeriodSelect.value));
  const selectedCategory = diaryCategoryFilter.value;
  const term = normalizeText(diarySearchInput.value.trim());
  const records = periodRecords.filter((record) => {
    if (selectedCategory && record.mealName !== selectedCategory) return false;
    if (!term) return true;
    return normalizeText(`${record.mealName} ${(record.foods || []).map((food) => food.description).join(" ")}`).includes(term);
  });
  const rows = flattenDiaryRecords(records);
  const pageSize = Number(diaryPageSizeSelect.value);
  const pageCount = Math.max(1, Math.ceil(rows.length / pageSize));
  diaryPage = Math.min(diaryPage, pageCount);
  const pageRows = rows.slice((diaryPage - 1) * pageSize, diaryPage * pageSize);
  diaryCurrentRowCount = rows.length;
  diaryTableBody.replaceChildren();
  visibleDiaryFoodIds = [];

  for (const { record, food } of pageRows) {
    const row = document.createElement("tr");
    const selectionCell = document.createElement("td");
    selectionCell.className = "selection-col";
    const rowCheckbox = document.createElement("input");
    rowCheckbox.type = "checkbox";
    rowCheckbox.className = "diary-checkbox diary-row-select";
    rowCheckbox.disabled = !food;
    if (food) {
      rowCheckbox.value = String(food.id);
      rowCheckbox.setAttribute("aria-label", `Selecionar ${food.description}, ${record.mealName}, ${record.consumedOn}`);
      visibleDiaryFoodIds.push(rowCheckbox.value);
    } else {
      rowCheckbox.setAttribute("aria-label", `Nenhum alimento registrado em ${record.mealName}`);
    }
    selectionCell.append(rowCheckbox);
    const dateCell = document.createElement("td");
    dateCell.textContent = new Intl.DateTimeFormat("pt-BR", { day: "2-digit", month: "2-digit", year: "numeric" }).format(parseLocalDate(record.consumedOn));

    const mealCell = document.createElement("td");
    const mealChip = document.createElement("span");
    mealChip.className = "meal-chip";
    const normalizedMeal = normalizeText(record.mealName || "");
    mealChip.dataset.mealKind = normalizedMeal.includes("almoco") ? "almoco"
      : normalizedMeal.includes("lanche") ? "lanche"
        : normalizedMeal.includes("jantar") ? "jantar" : "cafe";
    mealChip.textContent = record.mealName;
    mealCell.append(mealChip);

    const foodCell = document.createElement("td");
    foodCell.textContent = food?.description || "Nenhum alimento adicionado";
    const amountCell = document.createElement("td");
    amountCell.textContent = food ? formatNumber(food.quantityG, "g") : "—";
    const caloriesCell = document.createElement("td");
    caloriesCell.textContent = food ? formatNumber(food.nutrients?.energyKcal, "kcal") : "—";

    row.append(selectionCell, dateCell, mealCell, foodCell, amountCell, caloriesCell);
    for (const key of ["carbohydrateG", "proteinG", "lipidsG"]) {
      const cell = document.createElement("td");
      if (food) {
        const value = document.createElement("span");
        value.className = "macro-value";
        value.textContent = formatNumber(food.nutrients?.[key], "g");
        cell.append(value);
      } else {
        cell.textContent = "—";
      }
      row.append(cell);
    }
    diaryTableBody.append(row);
  }

  updateDiarySelectionUI();
  if (rows.length === 0) {
    const hasPeriodRecords = periodRecords.length > 0;
    diaryEmpty.textContent = hasPeriodRecords
      ? "Nenhum resultado para a busca ou os filtros selecionados. Ajuste os critérios e tente novamente."
      : "Nenhuma refeição registrada neste período.";
  }
  setDiaryLoadingState(rows.length ? "ready" : "empty");
  diaryPageIndicator.textContent = `Página ${diaryPage} de ${pageCount}`;
  diaryPrevPage.disabled = diaryPage <= 1;
  diaryNextPage.disabled = diaryPage >= pageCount;
}

async function loadDiary() {
  if (!currentAccount) {
    diaryLoadSequence += 1;
    return;
  }
  const requestSequence = ++diaryLoadSequence;
  setDiaryLoadingState("loading");
  setBanner("");
  try {
    const records = await apiFetch("/api/consumption");
    if (requestSequence !== diaryLoadSequence || !currentAccount) return;
    diaryRecords = Array.isArray(records) ? records : [];
    const currentFoodIds = new Set(diaryRecords.flatMap((record) => (record.foods || []).map((food) => String(food.id))));
    for (const id of selectedDiaryFoodIds) {
      if (!currentFoodIds.has(id)) selectedDiaryFoodIds.delete(id);
    }
    populateDiaryCategories();
    updateDiarySummary();
    buildDiaryRows();
  } catch (error) {
    if (requestSequence !== diaryLoadSequence || !currentAccount) return;
    diaryErrorMessage.textContent = error.message || "Não foi possível carregar o diário alimentar.";
    setDiaryLoadingState("error");
  }
}

function buildFoodSelect() {
  const select = document.createElement("select");
  select.name = "tacoFoodId";
  select.required = true;
  select.setAttribute("aria-label", "Selecionar alimento TACO");
  const placeholder = document.createElement("option");
  placeholder.value = "";
  placeholder.textContent = foods.length
    ? "Selecione um alimento da TACO..."
    : "Carregando alimentos TACO...";
  select.append(placeholder);
  for (const food of foods) {
    const option = document.createElement("option");
    option.value = String(food.id);
    option.textContent = `${food.description} (${food.category})`;
    select.append(option);
  }
  return select;
}

function buildFoodTable(items, onUpdateQty, onDeleteFood) {
  if (!items || items.length === 0) {
    const empty = document.createElement("p");
    empty.className = "muted";
    empty.textContent = "Nenhum alimento adicionado ainda.";
    return empty;
  }

  const table = document.createElement("table");
  table.className = "food-table";
  table.innerHTML = `
    <thead>
      <tr>
        <th scope="col">Alimento</th>
        <th scope="col">Qtd (g)</th>
        <th scope="col">Energia</th>
        <th scope="col">Prot.</th>
        <th scope="col">Carb.</th>
        <th scope="col">Gord.</th>
        <th scope="col">Ações</th>
      </tr>
    </thead>
  `;
  const tbody = document.createElement("tbody");

  for (const food of items) {
    const tr = document.createElement("tr");

    const tdName = document.createElement("td");
    tdName.dataset.label = "Alimento";
    tdName.textContent = food.description;

    const tdQty = document.createElement("td");
    tdQty.dataset.label = "Quantidade (g)";
    const qtyInput = document.createElement("input");
    qtyInput.name = "quantityG";
    qtyInput.type = "number";
    qtyInput.min = "0.001";
    qtyInput.step = "0.001";
    qtyInput.value = String(food.quantityG);
    qtyInput.className = "qty-inline";
    qtyInput.setAttribute("aria-label", `Quantidade em gramas para ${food.description}`);
    tdQty.append(qtyInput);

    const tdKcal = document.createElement("td");
    tdKcal.dataset.label = "Energia";
    tdKcal.textContent = formatNumber(food.nutrients?.energyKcal, "kcal");

    const tdProt = document.createElement("td");
    tdProt.dataset.label = "Proteínas";
    tdProt.textContent = formatNumber(food.nutrients?.proteinG, "g");

    const tdCarb = document.createElement("td");
    tdCarb.dataset.label = "Carboidratos";
    tdCarb.textContent = formatNumber(food.nutrients?.carbohydrateG, "g");

    const tdLip = document.createElement("td");
    tdLip.dataset.label = "Gorduras";
    tdLip.textContent = formatNumber(food.nutrients?.lipidsG, "g");

    const tdActions = document.createElement("td");
    tdActions.dataset.label = "Ações";
    tdActions.className = "entity-actions";
    const saveBtn = document.createElement("button");
    saveBtn.type = "button";
    saveBtn.className = "btn-secondary btn-sm";
    saveBtn.textContent = "Atualizar";
    saveBtn.setAttribute("aria-label", `Atualizar quantidade de ${food.description}`);
    saveBtn.addEventListener("click", () => onUpdateQty(food.id, Number(qtyInput.value)));

    const delBtn = document.createElement("button");
    delBtn.type = "button";
    delBtn.className = "btn-danger btn-sm";
    delBtn.textContent = "Remover";
    delBtn.setAttribute("aria-label", `Remover ${food.description}`);
    delBtn.addEventListener("click", () => onDeleteFood(food.id));

    tdActions.append(saveBtn, delBtn);
    tr.append(tdName, tdQty, tdKcal, tdProt, tdCarb, tdLip, tdActions);
    tbody.append(tr);
  }

  table.append(tbody);
  return table;
}

// --- TACO CALCULATOR ---
function renderNutrition() {
  if (!selectedFood) return;
  const grams = Number(gramsInput.value);
  if (!Number.isFinite(grams) || grams <= 0) {
    statusMessage.textContent = "Informe uma quantidade maior que zero gramas.";
    nutritionList.replaceChildren();
    return;
  }

  statusMessage.textContent = `Valores calculados para ${new Intl.NumberFormat("pt-BR").format(grams)} g. A tabela apresenta a composição por 100 g.`;
  const nutrients = [
    ["Energia", selectedFood.energy_kcal, "kcal"],
    ["Proteínas", selectedFood.protein_g, "g"],
    ["Carboidratos", selectedFood.carbohydrate_g, "g"],
    ["Gorduras", selectedFood.lipids_g, "g"],
  ];

  nutritionList.replaceChildren();
  for (const [label, value, unit] of nutrients) {
    const item = document.createElement("li");
    const name = document.createElement("span");
    const result = document.createElement("strong");
    name.textContent = label;
    result.textContent = formatProportional(value, unit, grams);
    item.append(name, result);
    nutritionList.append(item);
  }
}

async function selectFood(food) {
  statusMessage.textContent = "Carregando composição nutricional...";
  try {
    selectedFood = await apiFetch(`/api/foods/${food.id}`);
    selectedName.textContent = selectedFood.description;
    selectedCategory.textContent = selectedFood.category || "";
    selectedSection.hidden = false;
    gramsInput.value = "100";
    renderNutrition();
  } catch (error) {
    selectedFood = null;
    selectedSection.hidden = true;
    statusMessage.textContent = error.message;
  }
}

function renderResults() {
  const term = normalizeText(searchInput.value.trim());
  const matches = foods
    .filter((food) => normalizeText(food.description).includes(term))
    .slice(0, 30);

  resultsList.replaceChildren();
  for (const food of matches) {
    const item = document.createElement("li");
    const button = document.createElement("button");
    button.type = "button";
    button.textContent = `${food.description} (${food.category})`;
    button.addEventListener("click", () => selectFood(food));
    item.append(button);
    resultsList.append(item);
  }

  if (matches.length === 0) {
    if (term) {
      statusMessage.textContent = `Nenhum alimento encontrado para “${searchInput.value.trim()}”. Limpe a busca ou tente outro termo.`;
      clearSearchBtn.hidden = false;
    } else {
      statusMessage.textContent = "Nenhum alimento disponível na TACO.";
      clearSearchBtn.hidden = true;
    }
  } else {
    const resultLabel = matches.length === 1 ? "1 resultado exibido" : `${matches.length} resultados exibidos`;
    statusMessage.textContent = `${resultLabel}, de ${foods.length} alimentos da TACO.`;
    clearSearchBtn.hidden = true;
  }
}

async function loadFoods() {
  statusMessage.textContent = "Carregando alimentos da TACO...";
  try {
    const payload = await apiFetch("/api/foods");
    foods = payload.foods || [];
    renderResults();
    if (currentAccount && activeTab === "plans") loadPlans();
    if (currentAccount && activeTab === "consumption") loadConsumption();
  } catch (error) {
    statusMessage.textContent = `${error.message} Verifique se o backend Java está em execução e se há conexão com a internet.`;
  }
}

// --- PLANS ---
async function loadPlans() {
  if (!currentAccount) return;
  try {
    const plans = await apiFetch("/api/plans");
    renderPlans(plans);
  } catch (error) {
    setBanner(error.message, true);
  }
}

function renderPlans(plans) {
  plansList.replaceChildren();
  if (!plans || plans.length === 0) {
    const empty = document.createElement("p");
    empty.className = "muted";
    empty.textContent = "Você ainda não possui planos alimentares. Crie um acima.";
    plansList.append(empty);
    return;
  }

  for (const plan of plans) {
    const card = document.createElement("article");
    card.className = "entity-card";

    const header = document.createElement("div");
    header.className = "entity-header";
    const title = document.createElement("h3");
    title.textContent = plan.name;

    const actions = document.createElement("div");
    actions.className = "entity-actions";
    const renameBtn = document.createElement("button");
    renameBtn.type = "button";
    renameBtn.className = "btn-secondary btn-sm";
    renameBtn.textContent = "Renomear";
    renameBtn.addEventListener("click", async () => {
      const nextName = prompt("Novo nome do plano:", plan.name);
      if (!nextName || !nextName.trim()) return;
      try {
        await apiFetch(`/api/plans/${plan.id}`, { method: "PUT", body: { name: nextName.trim() } });
        setBanner("Plano atualizado.");
        loadPlans();
      } catch (err) {
        setBanner(err.message, true);
      }
    });

    const deleteBtn = document.createElement("button");
    deleteBtn.type = "button";
    deleteBtn.className = "btn-danger btn-sm";
    deleteBtn.textContent = "Excluir plano";
    deleteBtn.addEventListener("click", async () => {
      const mealCount = plan.meals?.length ?? 0;
      const confirmed = await requestConfirmation({
        title: `Excluir plano “${plan.name}”?`,
        message: `O plano e ${formatCount(mealCount, "refeição associada", "refeições associadas")} serão excluídos permanentemente. Os registros históricos de consumo serão preservados.`,
        confirmLabel: "Excluir plano",
      });
      if (!confirmed) return;
      try {
        await apiFetch(`/api/plans/${plan.id}`, { method: "DELETE" });
        setBanner("Plano excluído (registros de consumo preservados).");
        loadPlans();
      } catch (err) {
        setBanner(err.message, true);
      }
    });

    actions.append(renameBtn, deleteBtn);
    header.append(title, actions);
    card.append(header, buildTotalsElement(plan.totals, false));

    const addMealForm = document.createElement("form");
    addMealForm.className = "inline-form";
    const mealInput = document.createElement("input");
    mealInput.id = `new-meal-${plan.id}`;
    mealInput.name = "mealName";
    mealInput.type = "text";
    mealInput.required = true;
    mealInput.maxLength = 120;
    mealInput.placeholder = "Nova refeição no plano (ex.: Almoço)";
    const mealLabel = document.createElement("label");
    mealLabel.className = "sr-only";
    mealLabel.htmlFor = mealInput.id;
    mealLabel.textContent = `Nome da nova refeição no plano ${plan.name}`;
    const mealBtn = document.createElement("button");
    mealBtn.type = "submit";
    mealBtn.className = "btn-plan btn-sm";
    mealBtn.textContent = "Adicionar refeição";
    addMealForm.append(mealLabel, mealInput, mealBtn);
    addMealForm.addEventListener("submit", async (e) => {
      e.preventDefault();
      try {
        await apiFetch(`/api/plans/${plan.id}/meals`, {
          method: "POST",
          body: { name: mealInput.value.trim() },
        });
        setBanner("Refeição adicionada ao plano.");
        loadPlans();
      } catch (err) {
        setBanner(err.message, true);
      }
    });
    card.append(addMealForm);

    for (const meal of plan.meals || []) {
      const mealCard = document.createElement("div");
      mealCard.className = "meal-card";

      const mealHeader = document.createElement("div");
      mealHeader.className = "entity-header";
      const mealTitle = document.createElement("h4");
      mealTitle.textContent = meal.name;
      const mealDel = document.createElement("button");
      mealDel.type = "button";
      mealDel.className = "btn-danger btn-sm";
      mealDel.textContent = "Excluir refeição";
      mealDel.addEventListener("click", async () => {
        const foodCount = meal.foods?.length ?? 0;
        const confirmed = await requestConfirmation({
          title: `Excluir refeição “${meal.name}”?`,
          message: `A refeição e ${formatCount(foodCount, "alimento associado", "alimentos associados")} serão excluídos permanentemente deste plano.`,
          confirmLabel: "Excluir refeição",
        });
        if (!confirmed) return;
        try {
          await apiFetch(`/api/plans/${plan.id}/meals/${meal.id}`, { method: "DELETE" });
          setBanner("Refeição removida do plano.");
          loadPlans();
        } catch (err) {
          setBanner(err.message, true);
        }
      });
      mealHeader.append(mealTitle, mealDel);
      mealCard.append(mealHeader, buildTotalsElement(meal.totals, false));

      const addFoodForm = document.createElement("form");
      addFoodForm.className = "inline-form";
      const foodSelect = buildFoodSelect();
      const qtyInput = document.createElement("input");
      qtyInput.id = `plan-quantity-${plan.id}-${meal.id}`;
      qtyInput.name = "quantityG";
      qtyInput.type = "number";
      qtyInput.min = "0.001";
      qtyInput.step = "0.001";
      qtyInput.value = "100";
      qtyInput.required = true;
      qtyInput.className = "qty-input";
      qtyInput.placeholder = "Gramas";
      const qtyLabel = document.createElement("label");
      qtyLabel.className = "sr-only";
      qtyLabel.htmlFor = qtyInput.id;
      qtyLabel.textContent = `Quantidade em gramas para adicionar a ${meal.name}, no plano ${plan.name}`;
      const addFoodBtn = document.createElement("button");
      addFoodBtn.type = "submit";
      addFoodBtn.className = "btn-secondary btn-sm";
      addFoodBtn.textContent = "Adicionar alimento";
      addFoodForm.append(foodSelect, qtyLabel, qtyInput, addFoodBtn);
      addFoodForm.addEventListener("submit", async (e) => {
        e.preventDefault();
        try {
          await apiFetch(`/api/plans/${plan.id}/meals/${meal.id}/foods`, {
            method: "POST",
            body: { tacoFoodId: Number(foodSelect.value), quantityG: Number(qtyInput.value) },
          });
          setBanner("Alimento adicionado ao plano.");
          loadPlans();
        } catch (err) {
          setBanner(err.message, true);
        }
      });

      mealCard.append(
        addFoodForm,
        buildFoodTable(
          meal.foods,
          async (foodId, quantityG) => {
            try {
              await apiFetch(`/api/plans/${plan.id}/meals/${meal.id}/foods/${foodId}`, {
                method: "PUT",
                body: { quantityG },
              });
              setBanner("Quantidade atualizada.");
              loadPlans();
            } catch (err) {
              setBanner(err.message, true);
            }
          },
          async (foodId) => {
            const food = meal.foods.find((item) => item.id === foodId);
            const foodName = food?.description || "este alimento";
            const confirmed = await requestConfirmation({
              title: `Remover “${foodName}” do plano?`,
              message: "O alimento será removido permanentemente desta refeição e os totais nutricionais serão atualizados.",
              confirmLabel: "Remover alimento",
            });
            if (!confirmed) return;
            try {
              await apiFetch(`/api/plans/${plan.id}/meals/${meal.id}/foods/${foodId}`, {
                method: "DELETE",
              });
              setBanner("Alimento removido.");
              loadPlans();
            } catch (err) {
              setBanner(err.message, true);
            }
          }
        )
      );
      card.append(mealCard);
    }

    plansList.append(card);
  }
}

// --- CONSUMPTION ---
async function loadConsumption() {
  if (!currentAccount) return;
  const date = consumptionDateInput.value || todayIso();
  consumptionDateInput.value = date;
  try {
    const summary = await apiFetch(`/api/consumption?date=${encodeURIComponent(date)}`);
    renderConsumption(summary);
  } catch (error) {
    setBanner(error.message, true);
  }
}

function renderConsumption(summary) {
  const newDailyCard = buildTotalsElement(summary.totals, true);
  newDailyCard.id = "daily-totals-card";
  document.querySelector("#daily-totals-card").replaceWith(newDailyCard);

  consumptionList.replaceChildren();
  const records = summary.records || [];
  if (records.length === 0) {
    const empty = document.createElement("p");
    empty.className = "muted";
    empty.textContent = "Nenhum consumo registrado para esta data.";
    consumptionList.append(empty);
    return;
  }

  for (const record of records) {
    const card = document.createElement("article");
    card.className = "entity-card";

    const header = document.createElement("div");
    header.className = "entity-header";
    const title = document.createElement("h3");
    title.textContent = `${record.mealName} (${record.consumedOn})`;

    const actions = document.createElement("div");
    actions.className = "entity-actions";
    const renameBtn = document.createElement("button");
    renameBtn.type = "button";
    renameBtn.className = "btn-secondary btn-sm";
    renameBtn.textContent = "Editar";
    renameBtn.addEventListener("click", async () => {
      const nextMeal = prompt("Nome da refeição:", record.mealName);
      if (!nextMeal || !nextMeal.trim()) return;
      try {
        await apiFetch(`/api/consumption/${record.id}`, {
          method: "PUT",
          body: { consumedOn: record.consumedOn, mealName: nextMeal.trim() },
        });
        setBanner("Registro de consumo atualizado.");
        loadConsumption();
      } catch (err) {
        setBanner(err.message, true);
      }
    });

    const delBtn = document.createElement("button");
    delBtn.type = "button";
    delBtn.className = "btn-danger btn-sm";
    delBtn.textContent = "Excluir";
    delBtn.addEventListener("click", async () => {
      const foodCount = record.foods?.length ?? 0;
      const confirmed = await requestConfirmation({
        title: `Excluir registro “${record.mealName}”?`,
        message: `O registro desta data e ${formatCount(foodCount, "alimento associado", "alimentos associados")} serão excluídos permanentemente.`,
        confirmLabel: "Excluir registro",
      });
      if (!confirmed) return;
      try {
        await apiFetch(`/api/consumption/${record.id}`, { method: "DELETE" });
        setBanner("Registro de consumo excluído.");
        loadConsumption();
      } catch (err) {
        setBanner(err.message, true);
      }
    });

    actions.append(renameBtn, delBtn);
    header.append(title, actions);
    card.append(header, buildTotalsElement(record.totals, true));

    const addFoodForm = document.createElement("form");
    addFoodForm.className = "inline-form";
    const foodSelect = buildFoodSelect();
    const qtyInput = document.createElement("input");
    qtyInput.id = `consumption-quantity-${record.id}`;
    qtyInput.name = "quantityG";
    qtyInput.type = "number";
    qtyInput.min = "0.001";
    qtyInput.step = "0.001";
    qtyInput.value = "100";
    qtyInput.required = true;
    qtyInput.className = "qty-input";
    qtyInput.placeholder = "Gramas";
    const qtyLabel = document.createElement("label");
    qtyLabel.className = "sr-only";
    qtyLabel.htmlFor = qtyInput.id;
    qtyLabel.textContent = `Quantidade em gramas para registrar em ${record.mealName}`;
    const addFoodBtn = document.createElement("button");
    addFoodBtn.type = "submit";
    addFoodBtn.className = "btn-consumption btn-sm";
    addFoodBtn.textContent = "Registrar alimento";
    addFoodForm.append(foodSelect, qtyLabel, qtyInput, addFoodBtn);
    addFoodForm.addEventListener("submit", async (e) => {
      e.preventDefault();
      try {
        await apiFetch(`/api/consumption/${record.id}/foods`, {
          method: "POST",
          body: { tacoFoodId: Number(foodSelect.value), quantityG: Number(qtyInput.value) },
        });
        setBanner("Alimento registrado no consumo.");
        loadConsumption();
      } catch (err) {
        setBanner(err.message, true);
      }
    });

    card.append(
      addFoodForm,
      buildFoodTable(
        record.foods,
        async (foodId, quantityG) => {
          try {
            await apiFetch(`/api/consumption/${record.id}/foods/${foodId}`, {
              method: "PUT",
              body: { quantityG },
            });
            setBanner("Quantidade consumida atualizada.");
            loadConsumption();
          } catch (err) {
            setBanner(err.message, true);
          }
        },
        async (foodId) => {
          const food = record.foods.find((item) => item.id === foodId);
          const foodName = food?.description || "este alimento";
          const confirmed = await requestConfirmation({
            title: `Remover “${foodName}” do consumo?`,
            message: "O alimento será removido permanentemente deste registro diário e os totais nutricionais serão atualizados.",
            confirmLabel: "Remover alimento",
          });
          if (!confirmed) return;
          try {
            await apiFetch(`/api/consumption/${record.id}/foods/${foodId}`, {
              method: "DELETE",
            });
            setBanner("Alimento removido do consumo.");
            loadConsumption();
          } catch (err) {
            setBanner(err.message, true);
          }
        }
      )
    );
    consumptionList.append(card);
  }
}

// --- AUTH & TABS ---
function updateAuthUI() {
  const loggedIn = Boolean(currentAccount);
  document.body.classList.toggle("is-anonymous", !loggedIn);
  authPanel.hidden = loggedIn;
  sessionBar.hidden = !loggedIn;
  logoutBtn.hidden = !loggedIn;
  sessionEmail.textContent = loggedIn ? currentAccount.email : "";

  for (const btn of tabButtons) {
    if (btn.dataset.requiresAuth === "true") {
      btn.hidden = !loggedIn;
    }
  }
  if (!loggedIn && activeTab !== "taco") {
    switchTab("taco");
  }
}

function closeMobileNavigation(returnFocus = false) {
  const focusWasInsideNavigation = appNavigation.contains(document.activeElement);
  appNavigation.classList.remove("is-open");
  navigationScrim.hidden = true;
  mobileMenuBtn.setAttribute("aria-expanded", "false");
  mobileMenuBtn.setAttribute("aria-label", "Abrir navegação");
  document.body.classList.remove("navigation-open");
  if (returnFocus && focusWasInsideNavigation && window.matchMedia("(max-width: 700px)").matches) {
    mobileMenuBtn.focus();
  }
}

function switchTab(tabName) {
  if (!tabSections[tabName]) return;
  if (tabName !== "taco" && !currentAccount) {
    switchTab("taco");
    setBanner("Entre ou crie uma conta para acessar esta funcionalidade.", true);
    return;
  }
  activeTab = tabName;
  const titles = {
    diary: "Diário alimentar",
    taco: "Consulta TACO",
    plans: "Plano alimentar",
    consumption: "Consumo por data",
  };
  pageTitle.textContent = titles[tabName];
  document.title = `${titles[tabName]} | Macroflow`;
  for (const btn of tabButtons) {
    const isActive = btn.dataset.tab === tabName;
    btn.classList.toggle("is-active", isActive);
    btn.setAttribute("aria-selected", String(isActive));
    btn.tabIndex = isActive ? 0 : -1;
  }
  for (const [key, section] of Object.entries(tabSections)) {
    section.hidden = key !== tabName;
  }
  setBanner("");
  if (tabName === "plans" && currentAccount) loadPlans();
  if (tabName === "consumption" && currentAccount) loadConsumption();
  if (tabName === "diary" && currentAccount) loadDiary();
  closeMobileNavigation(true);
}

async function checkSession() {
  try {
    currentAccount = await apiFetch("/api/session");
  } catch {
    currentAccount = null;
  }
  updateAuthUI();
  if (currentAccount) switchTab("diary");
}

loginForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  setBanner("");
  try {
    currentAccount = await apiFetch("/api/sessions", {
      method: "POST",
      body: {
        email: document.querySelector("#login-email").value.trim(),
        password: document.querySelector("#login-password").value,
      },
    });
    loginForm.reset();
    updateAuthUI();
    switchTab("diary");
    setBanner("Sessão iniciada.");
  } catch (err) {
    setBanner(err.message, true);
  }
});

registerForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  setBanner("");
  const email = document.querySelector("#register-email").value.trim();
  const password = document.querySelector("#register-password").value;
  try {
    await apiFetch("/api/accounts", { method: "POST", body: { email, password } });
    currentAccount = await apiFetch("/api/sessions", { method: "POST", body: { email, password } });
    registerForm.reset();
    updateAuthUI();
    switchTab("diary");
    setBanner("Conta criada e sessão iniciada.");
  } catch (err) {
    setBanner(err.message, true);
  }
});

logoutBtn.addEventListener("click", async () => {
  try {
    await apiFetch("/api/sessions/current", { method: "DELETE" });
  } finally {
    currentAccount = null;
    updateAuthUI();
    setBanner("Sessão encerrada.");
  }
});

deleteAccountBtn.addEventListener("click", async () => {
  const accountEmail = currentAccount.email;
  const confirmed = await requestConfirmation({
    title: "Excluir conta?",
    message: "A conta, todos os planos, os registros de consumo e os dados pessoais associados serão removidos permanentemente. Esta ação não pode ser desfeita.",
    confirmLabel: "Excluir conta",
    requiredText: { label: "o e-mail da conta", value: accountEmail },
  });
  if (!confirmed) return;
  try {
    await apiFetch("/api/accounts/current", {
      method: "DELETE",
      body: { confirm: true },
    });
    currentAccount = null;
    updateAuthUI();
    setBanner("Conta e dados pessoais removidos.");
  } catch (err) {
    setBanner(err.message, true);
  }
});

createPlanForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  try {
    await apiFetch("/api/plans", {
      method: "POST",
      body: { name: newPlanNameInput.value.trim() },
    });
    newPlanNameInput.value = "";
    setBanner("Plano criado.");
    loadPlans();
  } catch (err) {
    setBanner(err.message, true);
  }
});

createConsumptionForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  try {
    await apiFetch("/api/consumption", {
      method: "POST",
      body: {
        consumedOn: consumptionDateInput.value || todayIso(),
        mealName: newConsumptionMealInput.value.trim(),
      },
    });
    newConsumptionMealInput.value = "";
    setBanner("Refeição de consumo registrada.");
    loadConsumption();
  } catch (err) {
    setBanner(err.message, true);
  }
});

consumptionDateInput.addEventListener("change", loadConsumption);

diarySearchInput.addEventListener("input", () => {
  clearDiarySelection();
  diaryPage = 1;
  buildDiaryRows();
});
diaryCategoryFilter.addEventListener("change", () => {
  clearDiarySelection();
  diaryPage = 1;
  buildDiaryRows();
});
diaryPeriodSelect.addEventListener("change", () => {
  clearDiarySelection();
  diaryPage = 1;
  updateDiarySummary();
  buildDiaryRows();
});
diaryPageSizeSelect.addEventListener("change", () => {
  clearDiarySelection();
  diaryPage = 1;
  buildDiaryRows();
});
diaryTableBody.addEventListener("change", (event) => {
  const checkbox = event.target.closest(".diary-row-select");
  if (!checkbox || checkbox.disabled) return;
  if (checkbox.checked) selectedDiaryFoodIds.add(checkbox.value);
  else selectedDiaryFoodIds.delete(checkbox.value);
  updateDiarySelectionUI();
});
diarySelectPage.addEventListener("change", () => {
  for (const id of visibleDiaryFoodIds) {
    if (diarySelectPage.checked) selectedDiaryFoodIds.add(id);
    else selectedDiaryFoodIds.delete(id);
  }
  updateDiarySelectionUI();
});
diaryRetryBtn.addEventListener("click", loadDiary);
diaryPrevPage.addEventListener("click", () => {
  diaryPage = Math.max(1, diaryPage - 1);
  buildDiaryRows();
});
diaryNextPage.addEventListener("click", () => {
  diaryPage += 1;
  buildDiaryRows();
});
diaryAddBtn.addEventListener("click", () => {
  switchTab("consumption");
  newConsumptionMealInput.focus();
});
mobileMenuBtn.addEventListener("click", () => {
  const isOpen = !appNavigation.classList.contains("is-open");
  appNavigation.classList.toggle("is-open", isOpen);
  navigationScrim.hidden = !isOpen;
  mobileMenuBtn.setAttribute("aria-expanded", String(isOpen));
  mobileMenuBtn.setAttribute("aria-label", isOpen ? "Fechar navegação" : "Abrir navegação");
  document.body.classList.toggle("navigation-open", isOpen);
});
navigationScrim.addEventListener("click", () => closeMobileNavigation());
document.addEventListener("keydown", (event) => {
  if (event.key === "Escape" && appNavigation.classList.contains("is-open")) {
    closeMobileNavigation(true);
  }
});
for (const link of document.querySelectorAll("[data-tab-link]")) {
  link.addEventListener("click", (event) => {
    event.preventDefault();
    switchTab(link.dataset.tabLink);
  });
}

for (const btn of tabButtons) {
  btn.addEventListener("click", () => switchTab(btn.dataset.tab));
  btn.addEventListener("keydown", (event) => {
    const visibleTabs = [...tabButtons].filter((tab) => !tab.hidden);
    const index = visibleTabs.indexOf(btn);
    let nextIndex = null;
    if (event.key === "ArrowDown" || event.key === "ArrowRight") nextIndex = (index + 1) % visibleTabs.length;
    if (event.key === "ArrowUp" || event.key === "ArrowLeft") nextIndex = (index - 1 + visibleTabs.length) % visibleTabs.length;
    if (event.key === "Home") nextIndex = 0;
    if (event.key === "End") nextIndex = visibleTabs.length - 1;
    if (nextIndex !== null) {
      event.preventDefault();
      visibleTabs[nextIndex].focus();
    }
  });
}

searchInput.addEventListener("input", renderResults);
clearSearchBtn.addEventListener("click", () => {
  searchInput.value = "";
  renderResults();
  searchInput.focus();
});
gramsInput.addEventListener("input", renderNutrition);

consumptionDateInput.value = todayIso();
checkSession();
loadFoods();
