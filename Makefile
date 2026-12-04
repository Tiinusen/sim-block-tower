PYTHON ?= python3
EXPERIMENT ?= guided-lift
.PHONY: build test clean verify-migration

# Inactive frozen source is recoverable; no product build is enabled.
build:
	@$(PYTHON) -c "raise SystemExit('Main mod source consolidation is pending; frozen-source recovery is available; no product build is configured.')"

test:
	$(PYTHON) scripts/run_experiment.py $(EXPERIMENT)

# Supplemental read-only migration guard; not the default selected experiment.
verify-migration:
	$(PYTHON) -c "import sys; sys.exit(0 if __debug__ else 'Refusing optimized Python: verification requires assertions')"
	$(PYTHON) -B scripts/check_local_lineage.py
	$(PYTHON) -B scripts/check_preserved_source.py
	$(PYTHON) -B experiments/preserved/adapter-model-fixtures/check_fixture_pool.py
	$(PYTHON) -B scripts/check_frozen_transfer.py

clean:
	$(PYTHON) scripts/clean.py
