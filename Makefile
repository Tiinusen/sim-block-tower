PYTHON ?= python3
EXPERIMENT ?= guided-lift
.PHONY: build test clean verify-migration

# Main source and native build routing are intentionally not migrated yet.
build:
	@$(PYTHON) -c "raise SystemExit('Main mod source consolidation is pending; no product build is configured.')"

test:
	$(PYTHON) scripts/run_experiment.py $(EXPERIMENT)

# Supplemental read-only migration guard; not the default selected experiment.
verify-migration:
	$(PYTHON) -B scripts/check_local_lineage.py
	$(PYTHON) -B scripts/check_preserved_source.py
	$(PYTHON) -B experiments/preserved/adapter-model-fixtures/check_fixture_pool.py

clean:
	$(PYTHON) scripts/clean.py
