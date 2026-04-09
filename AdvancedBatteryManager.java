public class AdvancedBatteryManager {
    // Core Battery Specs
    private double nominalCapacityAh;
    private double currentCapacityAh;
    private double peukertConstant;

    // Thermal System Specs
    private double coreTemperatureCelsius;
    private double ambientTemperatureCelsius;
    private boolean isHeaterActive;

    // Constants for the simulation
    private static final double HEATER_DRAW_AMPS = 2.5; // Power cost to run the heater
    private static final double OPTIMAL_TEMP_C = 15.0;  // Target battery temperature
    private static final double CRITICAL_COLD_C = -5.0; // Temp where we MUST heat

    public AdvancedBatteryManager(double nominalCapacityAh, double peukertConstant, double ambientTemperatureCelsius) {
        this.nominalCapacityAh = nominalCapacityAh;
        this.currentCapacityAh = nominalCapacityAh;
        this.peukertConstant = peukertConstant;
        this.ambientTemperatureCelsius = ambientTemperatureCelsius;
        this.coreTemperatureCelsius = ambientTemperatureCelsius; // Starts at outside temp
        this.isHeaterActive = false;
    }

    /**
     * The "Brain" of the system. Decides if spending Amps to heat the battery
     * is mathematically worth the capacity we regain from warming it up.
     */
    private void manageThermalState() {
        if (coreTemperatureCelsius <= CRITICAL_COLD_C && currentCapacityAh > 2.0) {
            if (!isHeaterActive) {
                System.out.println("   [THERMAL] ❄️ Critical cold detected! Engaging battery heater.");
                isHeaterActive = true;
            }
        } else if (coreTemperatureCelsius >= OPTIMAL_TEMP_C) {
            if (isHeaterActive) {
                System.out.println("   [THERMAL] 🌡️ Optimal temp reached. Disabling heater to save power.");
                isHeaterActive = false;
            }
        }
    }

    /**
     * Simulates the robot running for a set amount of time.
     * Updates capacity, temperature, and runs the thermal management AI.
     */
    public void executeMissionTask(String taskName, double driveAndPlowAmps, int timeMinutes) {
        System.out.println("\n--- Executing: " + taskName + " ---");

        for (int minute = 1; minute <= timeMinutes; minute++) {
            // 1. Check if we need to turn the heater on or off
            manageThermalState();

            // 2. Calculate total current draw for this minute
            double totalAmps = driveAndPlowAmps;
            if (isHeaterActive) {
                totalAmps += HEATER_DRAW_AMPS;
                coreTemperatureCelsius += 1.2; // Heater warms battery by 1.2C per min
            } else {
                // Slowly cool down to ambient outside temperature
                if (coreTemperatureCelsius > ambientTemperatureCelsius) {
                    coreTemperatureCelsius -= 0.3;
                }
            }

            // 3. Drain battery using Peukert's Law (1 minute = 1/60th of an hour)
            double effectiveAmps = Math.pow(totalAmps, peukertConstant);
            double capacityDrained = effectiveAmps * (1.0 / 60.0);
            currentCapacityAh -= capacityDrained;

            if (currentCapacityAh <= 0) {
                System.out.println("🚨 SYSTEM FAILURE: Battery depleted at minute " + minute);
                currentCapacityAh = 0;
                break;
            }
        }

        printSystemTelemetry();
    }

    /**
     * Calculates effective battery percentage based on current cold weather degradation
     */
    public int getEffectiveBatteryPercentage() {
        double adjustedMax = nominalCapacityAh;
        if (coreTemperatureCelsius < 20) {
            // Lose 1.5% capacity for every degree below 20C
            adjustedMax = nominalCapacityAh * (1.0 - ((20 - coreTemperatureCelsius) * 0.015));
        }
        return (int) Math.max(0, Math.round((currentCapacityAh / adjustedMax) * 100.0));
    }

    private void printSystemTelemetry() {
        System.out.printf("   ⚙️ Core Temp: %.1f°C | Ambient: %.1f°C\n", coreTemperatureCelsius, ambientTemperatureCelsius);
        System.out.println("   🔋 Effective Charge: " + getEffectiveBatteryPercentage() + "% (" + String.format("%.2f", currentCapacityAh) + " Ah remaining)");
        System.out.println("   🔥 Heater Status: " + (isHeaterActive ? "ONLINE" : "OFFLINE"));
    }

    public static void main(String[] args) {
        // Start robot outside in a brutal -10C winter storm
        AdvancedBatteryManager winterRobot = new AdvancedBatteryManager(15.0, 1.2, -10.0);

        System.out.println("=== SYSTEM BOOT: COLD WEATHER START ===");

        // Task 1: Driving out of storage (Takes 15 mins, moderate draw)
        winterRobot.executeMissionTask("Deploying to Zone A", 1.5, 15);

        // Task 2: Heavy plowing (Takes 30 mins, high draw)
        winterRobot.executeMissionTask("Plowing Main Walkway", 5.0, 30);

        // Task 3: Spreading salt (Takes 20 mins, lower draw)
        winterRobot.executeMissionTask("Running Sprinkler Array", 2.0, 20);
    }
}