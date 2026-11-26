CREATE TABLE account (
    id UUID PRIMARY KEY,
    email VARCHAR(320) NOT NULL,
    password_hash TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX account_email_lower_unique
    ON account (LOWER(email));

CREATE TABLE diet_plan (
    id UUID PRIMARY KEY,
    account_id UUID NOT NULL REFERENCES account (id) ON DELETE CASCADE,
    name VARCHAR(160) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX diet_plan_account_id_index ON diet_plan (account_id);

CREATE TABLE planned_meal (
    id UUID PRIMARY KEY,
    diet_plan_id UUID NOT NULL REFERENCES diet_plan (id) ON DELETE CASCADE,
    name VARCHAR(120) NOT NULL,
    display_order INTEGER NOT NULL DEFAULT 0
);

CREATE INDEX planned_meal_diet_plan_id_index ON planned_meal (diet_plan_id);

CREATE TABLE planned_food (
    id UUID PRIMARY KEY,
    planned_meal_id UUID NOT NULL REFERENCES planned_meal (id) ON DELETE CASCADE,
    taco_food_id INTEGER NOT NULL CHECK (taco_food_id > 0),
    quantity_g NUMERIC(10, 3) NOT NULL CHECK (quantity_g > 0)
);

CREATE INDEX planned_food_planned_meal_id_index ON planned_food (planned_meal_id);

CREATE TABLE consumption_record (
    id UUID PRIMARY KEY,
    account_id UUID NOT NULL REFERENCES account (id) ON DELETE CASCADE,
    consumed_on DATE NOT NULL,
    meal_name VARCHAR(120) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX consumption_record_account_date_index
    ON consumption_record (account_id, consumed_on);

CREATE TABLE consumed_food (
    id UUID PRIMARY KEY,
    consumption_record_id UUID NOT NULL REFERENCES consumption_record (id) ON DELETE CASCADE,
    taco_food_id INTEGER NOT NULL CHECK (taco_food_id > 0),
    food_description VARCHAR(300) NOT NULL,
    source_version VARCHAR(40),
    quantity_g NUMERIC(10, 3) NOT NULL CHECK (quantity_g > 0),
    energy_kcal_per_100g NUMERIC(12, 5),
    protein_g_per_100g NUMERIC(12, 5),
    carbohydrate_g_per_100g NUMERIC(12, 5),
    lipids_g_per_100g NUMERIC(12, 5)
);

CREATE INDEX consumed_food_record_id_index ON consumed_food (consumption_record_id);