@echo off
setlocal EnableExtensions
cd /d "%~dp0"
where javac >nul 2>&1
if errorlevel 1 goto :error
where java >nul 2>&1
if errorlevel 1 goto :error
set "BUILD=%TEMP%\sbt-i05b-%RANDOM%-%RANDOM%"
mkdir "%BUILD%"
if errorlevel 1 goto :error
mkdir "%BUILD%\classes"
(for /r src %%F in (*.java) do @echo "%%F") > "%BUILD%\sources.txt"
javac --release 21 -d "%BUILD%\classes" @"%BUILD%\sources.txt"
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.FoundationSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.FoundationStressSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.AsyncFoundationSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.DebtRegressionSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.CheckpointRetentionSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.TowerRegistrySuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.LandEconomySuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.CalendarTimelineSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.ConstructionSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.PersonTravelSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.LiftFleetSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.BusinessEconomySuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.ServiceVisitSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.HotelSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.CondoSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.MaintenanceSecuritySuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.SearchRecoverySuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.HazardSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.ProgressionSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.DriverRecoverySuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.HeadlessScaleSuite
if errorlevel 1 goto :error
echo Managed directory rotation and 30-day managed integration: NOT_RUN on Windows; directory force/atomic rename not verified.
java -cp "%BUILD%\classes" com.simblocktower.foundation.AutonomousOfficeSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.AutonomousCrewSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.WorksiteSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.LiftAutomationSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.SharedShaftSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.CrewOrderSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.LogicalBuildSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.CommissioningSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.BuildPaymentSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.ReceptionBootstrapSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.TransportRecoverySuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.ConstructionRecoverySuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.ApplicantArrivalSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.ServiceDemandSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.IncidentDriverSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.HousingDriverSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.OfficeLifecycleSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.HotelDemandSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.HotelVipSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.ProgressionDriverSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.ScheduledServiceSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.WasteSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.QuoteRetentionSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.ArrivalSourceSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.RuntimePostSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.RoomVolumeSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.RoomInputSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.RoomProfileBindingSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.RoomProfileLifecycleSuite
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.ArchitectureGate
if errorlevel 1 goto :error
java -cp "%BUILD%\classes" com.simblocktower.foundation.SourceMetrics
if errorlevel 1 goto :error
rmdir /s /q "%BUILD%"
echo I0.17n JVM tests completed. Minecraft NOT_RUN.
exit /b 0
:error
echo I0.17n JVM tests FAILED. Java JDK 21 or newer required. No Minecraft launched.
pause
exit /b 1
