const globalStatus = document.querySelector("#global-status");
const authPanel = document.querySelector("#auth-panel");
const sessionBar = document.querySelector("#session-bar");
const sessionEmail = document.querySelector("#session-email");
const logoutBtn = document.querySelector("#logout-btn");
const deleteAccountBtn = document.querySelector("#delete-account-btn");
const loginForm = document.querySelector("#login-form");
const registerForm = document.querySelector("#register-form");
const tabButtons = document.querySelectorAll(".tab-btn");
const tabSections = {
  taco: document.querySelector("#tab-taco"),
  plans: document.querySelector("#tab-plans"),
  consumption: document.querySelector("#tab-consumption"),
};

// TACO calculator elements
const searchInput = document.querySelector("#food-search");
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

let foods = [];
let selectedFood = null;
let currentAccount = null;
let activeTab = "taco";

function todayIso() {
  const now = new Date();
  const offsetMs = now.getTimezoneOffset() * 60_000;
  return new Date(now.getTime() - offsetMs).toISOString().slice(0, 10);
}

function setBanner(message, isError = false) {
  if (!message) {
    globalStatus.hidden = true;
    globalStatus.textContent = "";
    globalStatus.classList.remove("is-error");
    return;
  }
  globalStatus.textContent = message;
  globalStatus.classList.toggle("is-error", isError);
  globalStatus.hidden = false;
}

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

function buildFoodSelect() {
  const select = document.createElement("select");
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
        <th>Alimento</th>
        <th>Qtd (g)</th>
        <th>Energia</th>
        <th>Prot.</th>
        <th>Carb.</th>
        <th>Gord.</th>
        <th>Ações</th>
      </tr>
    </thead>
  `;
  const tbody = document.createElement("tbody");

  for (const food of items) {
    const tr = document.createElement("tr");

    const tdName = document.createElement("td");
    tdName.textContent = food.description;

    const tdQty = document.createElement("td");
    const qtyInput = document.createElement("input");
    qtyInput.type = "number";
    qtyInput.min = "0.001";
    qtyInput.step = "0.001";
    qtyInput.value = String(food.quantityG);
    qtyInput.className = "qty-inline";
    qtyInput.setAttribute("aria-label", `Quantidade em gramas para ${food.description}`);
    tdQty.append(qtyInput);

    const tdKcal = document.createElement("td");
    tdKcal.textContent = formatNumber(food.nutrients?.energyKcal, "kcal");

    const tdProt = document.createElement("td");
    tdProt.textContent = formatNumber(food.nutrients?.proteinG, "g");

    const tdCarb = document.createElement("td");
    tdCarb.textContent = formatNumber(food.nutrients?.carbohydrateG, "g");

    const tdLip = document.createElement("td");
    tdLip.textContent = formatNumber(food.nutrients?.lipidsG, "g");

    const tdActions = document.createElement("td");
    tdActions.className = "entity-actions";
    const saveBtn = document.createElement("button");
    saveBtn.type = "button";
    saveBtn.className = "btn-secondary btn-sm";
    saveBtn.textContent = "Atualizar";
    saveBtn.addEventListener("click", () => onUpdateQty(food.id, Number(qtyInput.value)));

    const delBtn = document.createElement("button");
    delBtn.type = "button";
    delBtn.className = "btn-danger btn-sm";
    delBtn.textContent = "Remover";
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
    statusMessage.textContent = "Nenhum alimento encontrado na TACO.";
  } else {
    statusMessage.textContent = `${matches.length} resultado(s) exibido(s), de ${foods.length} alimentos da TACO.`;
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
    mealInput.type = "text";
    mealInput.required = true;
    mealInput.maxLength = 120;
    mealInput.placeholder = "Nova refeição no plano (ex.: Almoço)";
    const mealBtn = document.createElement("button");
    mealBtn.type = "submit";
    mealBtn.className = "btn-plan btn-sm";
    mealBtn.textContent = "Adicionar refeição";
    addMealForm.append(mealInput, mealBtn);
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
      qtyInput.type = "number";
      qtyInput.min = "0.001";
      qtyInput.step = "0.001";
      qtyInput.value = "100";
      qtyInput.required = true;
      qtyInput.className = "qty-input";
      qtyInput.placeholder = "Gramas";
      const addFoodBtn = document.createElement("button");
      addFoodBtn.type = "submit";
      addFoodBtn.className = "btn-secondary btn-sm";
      addFoodBtn.textContent = "Adicionar alimento";
      addFoodForm.append(foodSelect, qtyInput, addFoodBtn);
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
    qtyInput.type = "number";
    qtyInput.min = "0.001";
    qtyInput.step = "0.001";
    qtyInput.value = "100";
    qtyInput.required = true;
    qtyInput.className = "qty-input";
    qtyInput.placeholder = "Gramas";
    const addFoodBtn = document.createElement("button");
    addFoodBtn.type = "submit";
    addFoodBtn.className = "btn-consumption btn-sm";
    addFoodBtn.textContent = "Registrar alimento";
    addFoodForm.append(foodSelect, qtyInput, addFoodBtn);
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
  authPanel.hidden = loggedIn;
  sessionBar.hidden = !loggedIn;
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

function switchTab(tabName) {
  activeTab = tabName;
  for (const btn of tabButtons) {
    btn.classList.toggle("is-active", btn.dataset.tab === tabName);
  }
  for (const [key, section] of Object.entries(tabSections)) {
    section.hidden = key !== tabName;
  }
  setBanner("");
  if (tabName === "plans" && currentAccount) loadPlans();
  if (tabName === "consumption" && currentAccount) loadConsumption();
}

async function checkSession() {
  try {
    currentAccount = await apiFetch("/api/session");
  } catch {
    currentAccount = null;
  }
  updateAuthUI();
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
    switchTab("plans");
    setBanner("Sessão iniciada com sucesso.");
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
    switchTab("plans");
    setBanner("Conta criada e autenticada com sucesso.");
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
  const confirmed = window.confirm(
    "Tem certeza que deseja excluir sua conta e todos os seus planos e registros de consumo? Os dados no banco ativo serão removidos imediatamente e eventuais backups serão expurgados em até 30 dias."
  );
  if (!confirmed) return;
  try {
    await apiFetch("/api/accounts/current", {
      method: "DELETE",
      body: { confirm: true },
    });
    currentAccount = null;
    updateAuthUI();
    setBanner("Conta e dados pessoais removidos com sucesso.");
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

for (const btn of tabButtons) {
  btn.addEventListener("click", () => switchTab(btn.dataset.tab));
}

searchInput.addEventListener("input", renderResults);
gramsInput.addEventListener("input", renderNutrition);

consumptionDateInput.value = todayIso();
checkSession();
loadFoods();
