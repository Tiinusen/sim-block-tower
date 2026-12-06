PYTHON ?= python3
EXPERIMENT ?= guided-lift
.PHONY: build verify-product test test-historical test-active-foundation clean verify-migration

# Ordinary manual product client; exact inspected JAR, scoped development only.
build:
	$(PYTHON) -B scripts/native_activation.py --mode manual

# Strict product/activation verification (all previous JVM and preservation checks).
verify-product:
	$(PYTHON) -B scripts/native_activation.py --mode build

test:
	$(PYTHON) -B scripts/native_activation.py --mode test

test-historical:
	$(PYTHON) -B scripts/run_experiment.py $(EXPERIMENT)

test-active-foundation:
	$(PYTHON) -B scripts/run_active_foundation.py

# Supplemental read-only migration guard; not the default selected experiment.
verify-migration:
	$(PYTHON) -c "import sys; sys.exit(0 if __debug__ else 'Refusing optimized Python: verification requires assertions')"
	$(PYTHON) -B scripts/check_local_lineage.py
	$(PYTHON) -B scripts/check_preserved_source.py
	$(PYTHON) -B experiments/preserved/adapter-model-fixtures/check_fixture_pool.py
	$(PYTHON) -B scripts/check_frozen_transfer.py

clean:
	$(PYTHON) -B scripts/clean.py
