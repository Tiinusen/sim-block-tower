#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
build=$(mktemp -d)
trap 'rm -rf "$build"' EXIT
find src -type f -name '*.java' | sort > "$build/sources.txt"
javac --release 21 -d "$build/classes" @"$build/sources.txt"
java -cp "$build/classes" com.simblocktower.foundation.FoundationSuite
java -cp "$build/classes" com.simblocktower.foundation.FoundationStressSuite

java -cp "$build/classes" com.simblocktower.foundation.AsyncFoundationSuite
java -cp "$build/classes" com.simblocktower.foundation.DebtRegressionSuite
java -cp "$build/classes" com.simblocktower.foundation.CheckpointRetentionSuite
java -cp "$build/classes" com.simblocktower.foundation.TowerRegistrySuite
java -cp "$build/classes" com.simblocktower.foundation.LandEconomySuite
java -cp "$build/classes" com.simblocktower.foundation.CalendarTimelineSuite
java -cp "$build/classes" com.simblocktower.foundation.ConstructionSuite
java -cp "$build/classes" com.simblocktower.foundation.PersonTravelSuite
java -cp "$build/classes" com.simblocktower.foundation.LiftFleetSuite
java -cp "$build/classes" com.simblocktower.foundation.BusinessEconomySuite
java -cp "$build/classes" com.simblocktower.foundation.ServiceVisitSuite
java -cp "$build/classes" com.simblocktower.foundation.HotelSuite
java -cp "$build/classes" com.simblocktower.foundation.CondoSuite
java -cp "$build/classes" com.simblocktower.foundation.MaintenanceSecuritySuite
java -cp "$build/classes" com.simblocktower.foundation.SearchRecoverySuite
java -cp "$build/classes" com.simblocktower.foundation.HazardSuite
java -cp "$build/classes" com.simblocktower.foundation.ProgressionSuite
java -cp "$build/classes" com.simblocktower.foundation.DriverRecoverySuite
java -cp "$build/classes" com.simblocktower.foundation.HeadlessScaleSuite
java -cp "$build/classes" com.simblocktower.foundation.HeadlessIntegrationSuite
java -cp "$build/classes" com.simblocktower.foundation.HeadlessSaveSuite
java -cp "$build/classes" com.simblocktower.foundation.AutonomousOfficeSuite
java -cp "$build/classes" com.simblocktower.foundation.AutonomousCrewSuite
java -cp "$build/classes" com.simblocktower.foundation.WorksiteSuite
java -cp "$build/classes" com.simblocktower.foundation.LiftAutomationSuite
java -cp "$build/classes" com.simblocktower.foundation.SharedShaftSuite
java -cp "$build/classes" com.simblocktower.foundation.CrewOrderSuite
java -cp "$build/classes" com.simblocktower.foundation.LogicalBuildSuite
java -cp "$build/classes" com.simblocktower.foundation.CommissioningSuite
java -cp "$build/classes" com.simblocktower.foundation.BuildPaymentSuite
java -cp "$build/classes" com.simblocktower.foundation.ReceptionBootstrapSuite
java -cp "$build/classes" com.simblocktower.foundation.TransportRecoverySuite
java -cp "$build/classes" com.simblocktower.foundation.ConstructionRecoverySuite
java -cp "$build/classes" com.simblocktower.foundation.ApplicantArrivalSuite
java -cp "$build/classes" com.simblocktower.foundation.ServiceDemandSuite
java -cp "$build/classes" com.simblocktower.foundation.IncidentDriverSuite
java -cp "$build/classes" com.simblocktower.foundation.HousingDriverSuite
java -cp "$build/classes" com.simblocktower.foundation.OfficeLifecycleSuite
java -cp "$build/classes" com.simblocktower.foundation.HotelDemandSuite
java -cp "$build/classes" com.simblocktower.foundation.HotelVipSuite
java -cp "$build/classes" com.simblocktower.foundation.ProgressionDriverSuite
java -cp "$build/classes" com.simblocktower.foundation.ScheduledServiceSuite
java -cp "$build/classes" com.simblocktower.foundation.WasteSuite
java -cp "$build/classes" com.simblocktower.foundation.QuoteRetentionSuite
java -cp "$build/classes" com.simblocktower.foundation.ArrivalSourceSuite
java -cp "$build/classes" com.simblocktower.foundation.RuntimePostSuite
java -cp "$build/classes" com.simblocktower.foundation.RoomVolumeSuite
java -cp "$build/classes" com.simblocktower.foundation.RoomInputSuite
java -cp "$build/classes" com.simblocktower.foundation.RoomProfileBindingSuite
java -cp "$build/classes" com.simblocktower.foundation.RoomProfileLifecycleSuite
java -cp "$build/classes" com.simblocktower.foundation.ArchitectureGate
java -cp "$build/classes" com.simblocktower.foundation.SourceMetrics
