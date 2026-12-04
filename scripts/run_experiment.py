"""Run preserved headless experiment contracts in the disposable test output tree.

This runner does not qualify NeoForge/Minecraft behavior or run the main mod.
"""

if not __debug__:
    raise SystemExit('Refusing optimized Python: verification requires assertions')
from pathlib import Path
import argparse
import shutil
import subprocess
import sys

ROOT = Path(__file__).resolve().parent.parent
EXPERIMENTS = ROOT / 'experiments'
OUTPUT = ROOT / 'dist' / 'test'
DEFAULT = 'guided-lift'


def run(cmd, cwd):
    print('+', ' '.join(map(str, cmd)), flush=True)
    subprocess.run([str(x) for x in cmd], cwd=cwd, check=True, timeout=180)


def compile_sources(files, output):
    run(['javac', '--release', '21', '-encoding', 'UTF-8', '-d', output, *files], output.parent)


def execute(classname, output, *args):
    run(['java', '-ea', '-Xmx1024m', '-cp', output, classname, *args], output.parent)


def guided_lift(src, output):
    core = src / 'src/main/java/com/simblocktower/core'
    compile_sources(sorted(core.glob('*.java')) + [src / 'checks/JavaSyntaxAudit.java'], output)
    execute('com.simblocktower.core.LiftKernelStress', output, output.parent/'simulation-report.txt')
    execute('com.simblocktower.core.LiftVirtualShaftStress', output)
    for name in ['ShaftPlanContract', 'CabinEntranceGeometryContract', 'LiftPhysicalBridgeContract',
                 'StationLayoutContract', 'LatePlayerTicketContract', 'PlayerWaitCancellationContract',
                 'QueueFacingContract', 'PlayerSyncPolicyContract', 'CarrierPosePolicyContract',
                 'ShaftGroundOpeningContract', 'DockHandoffCoordinatorContract',
                 'MovingCarrierDeckPolicyContract', 'ShaftAnchorPolicyContract', 'PlayerBoardingEnvelopeContract']:
        execute('com.simblocktower.core.' + name, output)
    execute('JavaSyntaxAudit', output, src / 'src/main/java')


def chunk_treasury(src, output):
    base = src/'src/main/java/com/simblocktower/a0'
    compile_sources([base/'GuTrial.java',src/'checks/GuTrialTest.java',src/'checks/GuParse.java'],output)
    execute('com.simblocktower.a0.GuTrialTest',output)
    # GuEvidenceTest needs GuProbe.SUITE from the actual native source. A
    # syntax-only check does not compile or claim the native contract.
    execute('GuParse',output,*sorted(base.glob('*.java')))


def cross_domain(src, output):
    base=src/'src/main/java/com/simblocktower/i0'
    compile_sources(sorted(base.rglob('*.java'))+[src/'src/main/java/com/simblocktower/a0/A0B2GatewayCodec.java',src/'checks/A0ArchitectureMatrix.java',src/'checks/A0B2ContractSuite.java',src/'checks/JavaSyntaxAudit.java'],output)
    execute('A0ArchitectureMatrix',output)
    execute('com.simblocktower.a0.A0B2ContractSuite',output)
    execute('JavaSyntaxAudit',output,src/'src/main/java')


def design_counterexamples(src, output):
    for script in sorted((EXPERIMENTS/'preserved/design-counterexamples/checks').glob('*.py')):
        run([sys.executable, '-B', script], output.parent)


def preserved_witnesses(src, output):
    run([sys.executable, '-B', EXPERIMENTS/'capacity-and-shared-support/checks/verify-preserved-witnesses.py'], output.parent)


def transport_history(src, output):
    run([sys.executable, '-B', EXPERIMENTS/'world-npc-contracts/checks/transport-history/run_checks.py', output.parent], output.parent)
    run([sys.executable, '-B', EXPERIMENTS/'world-npc-contracts/checks/verify-producer-sources.py', output.parent/'producer-verification'], output.parent)


def poc_policies(src, output):
    src = EXPERIMENTS/'preserved/poc-recipes'
    core = src/'src/main/java/com/simblocktower/core'
    names = ['CoinMath','CoinTender','CrewRecoveryClock','RecoveryNudgePolicy','RoomSitePolicy','MarkerSitePolicy']
    compile_sources([core/(n+'.java') for n in names+['Geometry']] + [src/'tests'/(n+'Test.java') for n in names], output)
    for name in names: execute(name+'Test', output)


def poc_physical_policies(src, output):
    src = EXPERIMENTS/'preserved/poc-recipes'
    core = src/'src/main/java/com/simblocktower/core'
    names = ['Geometry','BlockStepLift','PhysicalLiftMotion','GridLiftCabin','LiftPassengerQueue','LiftQueueLayout','LiftSpeedProfile','LiftStationPolicy','LiftStressDistribution','VisitorJournal']
    tests = ['LobbyElevationTest','BlockStepLiftTest','PhysicalLiftMotionTest','GridLiftCabinTest','LiftPassengerQueueTest','VisitorJournalTest']
    compile_sources([core/(n+'.java') for n in names]+[src/'tests'/(n+'.java') for n in tests], output)
    scratch = output.parent/'tmp'; scratch.mkdir(exist_ok=True)
    for test in tests:
        run(['java','-ea','-Djava.io.tmpdir='+str(scratch),'-cp',output,test],output.parent)


def dispatch_model(src, output):
    compile_sources([EXPERIMENTS/'world-npc-contracts/checks/dispatch-model/A3DispatchPolicyContracts.java'],output)
    execute('com.simblocktower.a3.A3DispatchPolicyContracts',output)


def preserved_resources(src, output):
    run([sys.executable, '-B', EXPERIMENTS/'preserved/poc-recipes/checks/verify-preserved-resources.py'], output.parent)


def adapter_fixtures(src, output):
    run([sys.executable, '-B', EXPERIMENTS/'preserved/adapter-model-fixtures/check_fixture_pool.py', '--profile', 'I0.18zk', '--output', output.parent/'fixture-source'], output.parent)


def frozen_source(src, output):
    run([sys.executable, '-B', EXPERIMENTS/'preserved/frozen-baseline/restore.py', '--output', output.parent/'KALLKOD'], output.parent)


def zk_models(src, output):
    run([sys.executable, '-B', EXPERIMENTS/'preserved/adapter-model-fixtures/run_zk_models.py', '--output', output.parent/'replay'], output.parent)


def zk_negative_controls(src, output):
    for selection in ('pair-bootstrap','door','driver'):
        run([sys.executable, '-B', EXPERIMENTS/'preserved/adapter-model-fixtures/negative-controls/run_controls.py', '--selection', selection, '--output', output.parent/selection], output.parent)


def zj_independent(src, output):
    run([sys.executable, '-B', EXPERIMENTS/'capacity-and-shared-support/checks/zj-independent/replay.py', '--output', output.parent/'replay'], output.parent)


def k3r10d_independent(src, output):
    run([sys.executable, '-B', EXPERIMENTS/'preserved/chunk-boundary-audit/checks/k3r10d-independent/replay.py', '--output', output.parent/'replay'], output.parent)


RUNNERS = {'guided-lift': guided_lift, 'chunk-treasury-method': chunk_treasury, 'cross-domain-b2': cross_domain,
           'design-counterexamples': design_counterexamples, 'preserved-witnesses': preserved_witnesses, 'transport-history': transport_history, 'poc-policies': poc_policies, 'preserved-resources': preserved_resources, 'poc-physical-policies': poc_physical_policies, 'dispatch-model': dispatch_model, 'adapter-fixtures': adapter_fixtures, 'frozen-source': frozen_source, 'zk-models': zk_models, 'zk-negative-controls': zk_negative_controls, 'zj-independent': zj_independent, 'k3r10d-independent': k3r10d_independent}


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('experiment',nargs='?',default=DEFAULT,choices=sorted(RUNNERS))
    args=parser.parse_args()
    if args.experiment not in ('design-counterexamples', 'preserved-witnesses', 'transport-history', 'preserved-resources', 'frozen-source') and (not shutil.which('java') or not shutil.which('javac')):
        raise SystemExit('A JDK supporting --release 21 is required. Native experiments require JDK 25 separately.')
    # Refuse symlinked output roots, and make each run fresh without touching evidence.
    for p in (ROOT/'dist',OUTPUT,OUTPUT/args.experiment):
        if p.is_symlink() or (hasattr(p,'is_junction') and p.is_junction()):
            raise SystemExit(f'Refusing redirected output: {p}')
    out=OUTPUT/args.experiment
    if out.exists(): shutil.rmtree(out)
    classes=out/'classes'; classes.mkdir(parents=True)
    RUNNERS[args.experiment](EXPERIMENTS/args.experiment, classes)
    print('HEADLESS_MIGRATION_CHECK_PASS; NO_NATIVE_MINECRAFT_PROOF')


if __name__=='__main__':
    main()
