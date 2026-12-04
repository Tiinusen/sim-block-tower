#!/usr/bin/env python3
"""Independent, finite policy-model smoke test, NOT Minecraft runtime.

All-or-none acquisition of only the next short-lived physical step's leases;
external obstruction releases ordinary workspot/route leases and parks task in
visible BLOCKED_EXTERNAL, never fabricated DONE. Tests bounded progress of
other steps for small 3-task/3-resource combinations under a fair driver.
"""
from itertools import product
from dataclasses import dataclass

@dataclass
class Job:
    who: int
    wants: tuple
    state: str = 'READY'
    ticks_left: int = 2

CASES = 0
ASSERTIONS = 0
for requested in product(range(1, 8), repeat=3):
    for external in (-1, 0, 1, 2):
        CASES += 1
        jobs = [Job(i, tuple(r for r in range(3) if mask & (1 << r)), ticks_left=2 + i) for i, mask in enumerate(requested)]
        leases = {}
        for tick in range(25):
            # Every tick observes the already occupied resources, not merely plans.
            for job in jobs:
                if job.state == 'IN_STEP':
                    if job.who == external:
                        # External/vanilla block: no false ACK and no temporary hold.
                        job.state = 'BLOCKED_EXTERNAL'
                        for resource in job.wants:
                            assert leases.pop(resource, None) == job.who
                    else:
                        job.ticks_left -= 1
                        if job.ticks_left <= 0:
                            job.state = 'DONE'
                            for resource in job.wants:
                                assert leases.pop(resource, None) == job.who
            # Fair rotation; acquire all next-step leases or none (no hold & wait).
            for ordinal in range(3):
                job = jobs[(tick + ordinal) % 3]
                if job.state != 'READY':
                    continue
                if job.who == external:
                    job.state = 'BLOCKED_EXTERNAL'
                    continue
                if all(resource not in leases for resource in job.wants):
                    job.state = 'IN_STEP'
                    for resource in job.wants:
                        leases[resource] = job.who
            # An externally obstructed job cannot create a globally stalled queue.
            assert all(sum(1 for job in jobs if job.state == 'IN_STEP' and resource in job.wants) <= 1 for resource in leases)
        for job in jobs:
            assert job.state == ('BLOCKED_EXTERNAL' if job.who == external else 'DONE'), (requested, external, jobs)
            ASSERTIONS += 1
        assert not leases, (requested, external, leases)
        ASSERTIONS += 1
print(f"MODEL_CONTRACT_PASS {CASES} small configurations / {ASSERTIONS} terminal checks; "
      "all non-blocked steps complete and blocked steps remain visibly blocked. "
      "Pure policy model only; not a Minecraft/production implementation test.")
