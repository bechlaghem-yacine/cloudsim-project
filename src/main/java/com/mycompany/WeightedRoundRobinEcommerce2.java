
// }


package com.mycompany;

import org.cloudsimplus.brokers.DatacenterBroker;
import org.cloudsimplus.brokers.DatacenterBrokerSimple;
import org.cloudsimplus.builders.tables.CloudletsTableBuilder;
import org.cloudsimplus.cloudlets.Cloudlet;
import org.cloudsimplus.cloudlets.CloudletSimple;
import org.cloudsimplus.core.CloudSimPlus;
import org.cloudsimplus.datacenters.Datacenter;
import org.cloudsimplus.datacenters.DatacenterSimple;
import org.cloudsimplus.hosts.Host;
import org.cloudsimplus.hosts.HostSimple;
import org.cloudsimplus.power.models.PowerModelHostSimple;
import org.cloudsimplus.resources.Pe;
import org.cloudsimplus.resources.PeSimple;
import org.cloudsimplus.schedulers.cloudlet.CloudletSchedulerSpaceShared;
import org.cloudsimplus.schedulers.vm.VmSchedulerTimeShared;
import org.cloudsimplus.util.Log;
import org.cloudsimplus.vms.Vm;
import org.cloudsimplus.vms.VmSimple;

import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import java.text.SimpleDateFormat;
import java.util.Date;
public class WeightedRoundRobinEcommerce2 {
    
    // ===== SCENARIO CONFIGURATIONS =====
    
    // Scenario 1: Small Business (Low traffic)
    private static class SmallBusinessConfig {
        static final int HOSTS = 2;
        static final int HOST_PES = 8;
        static final long HOST_RAM = 8192; // 8GB
        static final int VMS = 6;
        static final int[] VM_PES = {4, 4, 2, 2, 1, 1};
        static final long[] VM_RAM = {4096, 4096, 2048, 2048, 1024, 1024};
        static final int CLOUDLETS = 30;
        static final long CLOUDLET_LENGTH = 5_000; 
        static final String NAME = "SMALL BUSINESS (Low Traffic)";
    }
    
 

    private static class MediumEcommerceConfig {
    static final int HOSTS = 4;
    static final int HOST_PES = 8;
    static final long HOST_RAM = 16384; // 16GB
    static final int VMS = 8; // REDUCED from 12 to 8
    static final int[] VM_PES = {4, 4, 2, 2, 2, 2, 1, 1}; // ADJUSTED to fit host capacity
    static final long[] VM_RAM = {4096, 4096, 2048, 2048, 2048, 2048, 1024, 1024}; // ADJUSTED RAM
    static final int CLOUDLETS = 80; // REDUCED from 100 to match VM reduction
    static final long CLOUDLET_LENGTH = 10_000; // Medium tasks
    static final String NAME = "MEDIUM E-COMMERCE (Normal Operations) - WEIGHTED ROUND ROBIN";
}
    
    private static class LargeEnterpriseConfig {
        static final int HOSTS = 8;
        static final int HOST_PES = 16; // More powerful hosts
        static final long HOST_RAM = 32768; // 32GB
        static final int VMS = 20;
        static final int[] VM_PES = {8, 8, 8, 8, 4, 4, 4, 4, 4, 2, 2, 2, 2, 2, 1, 1, 1, 1, 1, 1};
        static final long[] VM_RAM = {16384, 16384, 16384, 16384, 8192, 8192, 8192, 8192, 8192, 4096, 4096, 4096, 4096, 4096, 2048, 2048, 2048, 2048, 2048, 2048};
        static final int CLOUDLETS = 500;
        static final long CLOUDLET_LENGTH = 15_000; // Heavy tasks
        static final String NAME = "LARGE ENTERPRISE (Black Friday Peak)";
    }

    // Common configuration
    private static final long HOST_BW = 10000;
    private static final long HOST_STORAGE = 1_000_000;
    private static final double HOST_MAX_POWER = 1000;
    private static final double HOST_STATIC_POWER = 100;
    private static final long VM_BW = 1000;
    private static final long VM_STORAGE = 10_000;
    private static final int CLOUDLET_PES = 1;

    public static void main(String[] args) {
        System.out.println("=== WEIGHTED ROUND-ROBIN LOAD BALANCING - 3 SCENARIOS ===\n");
        
        // Run all three scenarios
        runScenario(SmallBusinessConfig.NAME, new SmallBusinessConfig());
        runScenario(MediumEcommerceConfig.NAME, new MediumEcommerceConfig());
        runScenario(LargeEnterpriseConfig.NAME, new LargeEnterpriseConfig());
    }
    
    private static void runScenario(String scenarioName, Object config) {
        System.out.println("\n" + "=".repeat(80));
        System.out.println("SCENARIO: " + scenarioName);
        System.out.println("=".repeat(80));
        
        Log.setLevel(ch.qos.logback.classic.Level.WARN);
        CloudSimPlus simulation = new CloudSimPlus();
        Datacenter datacenter = null;
        DatacenterBroker broker = null;
        List<Vm> vmList = null;
        List<Cloudlet> cloudletList = null;
        
        // Configure based on scenario type
        if (config instanceof SmallBusinessConfig) {
            datacenter = createDatacenter(simulation, SmallBusinessConfig.HOSTS, SmallBusinessConfig.HOST_PES, SmallBusinessConfig.HOST_RAM);
            broker = new WeightedRoundRobinBroker(simulation, SmallBusinessConfig.VM_PES);
            vmList = createHeterogeneousVmList(SmallBusinessConfig.VMS, SmallBusinessConfig.VM_PES, SmallBusinessConfig.VM_RAM);
            cloudletList = createCloudletList(SmallBusinessConfig.CLOUDLETS, SmallBusinessConfig.CLOUDLET_LENGTH);
        } 
        else if (config instanceof MediumEcommerceConfig) {
            datacenter = createDatacenter(simulation, MediumEcommerceConfig.HOSTS, MediumEcommerceConfig.HOST_PES, MediumEcommerceConfig.HOST_RAM);
            broker = new WeightedRoundRobinBroker(simulation, MediumEcommerceConfig.VM_PES);
            vmList = createHeterogeneousVmList(MediumEcommerceConfig.VMS, MediumEcommerceConfig.VM_PES, MediumEcommerceConfig.VM_RAM);
            cloudletList = createCloudletList(MediumEcommerceConfig.CLOUDLETS, MediumEcommerceConfig.CLOUDLET_LENGTH);
        }
        else if (config instanceof LargeEnterpriseConfig) {
            datacenter = createDatacenter(simulation, LargeEnterpriseConfig.HOSTS, LargeEnterpriseConfig.HOST_PES, LargeEnterpriseConfig.HOST_RAM);
            broker = new WeightedRoundRobinBroker(simulation, LargeEnterpriseConfig.VM_PES);
            vmList = createHeterogeneousVmList(LargeEnterpriseConfig.VMS, LargeEnterpriseConfig.VM_PES, LargeEnterpriseConfig.VM_RAM);
            cloudletList = createCloudletList(LargeEnterpriseConfig.CLOUDLETS, LargeEnterpriseConfig.CLOUDLET_LENGTH);
        }
        
        broker.submitVmList(vmList);
        broker.submitCloudletList(cloudletList);
        
        simulation.start();
        printDetailedResults(broker, vmList, cloudletList, simulation.clock(), config, scenarioName);
    }

    private static Datacenter createDatacenter(CloudSimPlus simulation, int hosts, int hostPes, long hostRam) {
        final var hostList = new ArrayList<Host>(hosts);
        for (int i = 0; i < hosts; i++) {
            hostList.add(createHost(hostPes, hostRam));
        }
        return new DatacenterSimple(simulation, hostList);
    }

    private static Host createHost(int hostPes, long hostRam) {
        final var peList = new ArrayList<Pe>(hostPes);
        for (int i = 0; i < hostPes; i++) {
            peList.add(new PeSimple(1000));
        }

        HostSimple host = (HostSimple) ((Host) new HostSimple(hostRam, HOST_BW, HOST_STORAGE, peList)
                .setPowerModel(new PowerModelHostSimple(HOST_MAX_POWER, HOST_STATIC_POWER)))
                .setVmScheduler(new VmSchedulerTimeShared());

        host.enableUtilizationStats();
        return host;
    }

    private static List<Vm> createHeterogeneousVmList(int vms, int[] vmPes, long[] vmRam) {
        final var list = new ArrayList<Vm>(vms);
        for (int i = 0; i < vms; i++) {
            final var vm = new VmSimple(1000, vmPes[i])
                    .setRam(vmRam[i])
                    .setBw(VM_BW)
                    .setSize(VM_STORAGE)
                    .setCloudletScheduler(new CloudletSchedulerSpaceShared());

            vm.enableUtilizationStats();
            list.add(vm);
        }
        return list;
    }

    private static List<Cloudlet> createCloudletList(int cloudlets, long cloudletLength) {
        final var list = new ArrayList<Cloudlet>(cloudlets);
        for (int i = 0; i < cloudlets; i++) {
            final var cloudlet = new CloudletSimple(cloudletLength, CLOUDLET_PES);
            list.add(cloudlet);
        }
        return list;
    }

    private static class WeightedRoundRobinBroker extends DatacenterBrokerSimple {
        private int lastVmIndex = -1;
        private final int[] weights;
        private final int[] currentCounts;
        private int totalWeight;

        public WeightedRoundRobinBroker(final CloudSimPlus simulation, int[] vmPes) {
            super(simulation);
            this.weights = vmPes; // Use VM PES as weights
            this.currentCounts = new int[weights.length];
            this.totalWeight = 0;
            for (int weight : weights) {
                totalWeight += weight;
            }
        }

        @Override
        protected Vm defaultVmMapper(final Cloudlet cloudlet) {
            if (getVmExecList().isEmpty()) {
                return Vm.NULL;
            }

            // Weighted round-robin algorithm
            for (int i = 0; i < getVmExecList().size(); i++) {
                lastVmIndex = (lastVmIndex + 1) % getVmExecList().size();
                Vm candidateVm = getVmExecList().get(lastVmIndex);
                int weight = weights[lastVmIndex];
                
                double expectedRatio = (double) weight / totalWeight;
                double actualRatio = (double) currentCounts[lastVmIndex] / (cloudlet.getId() + 1);
                
                if (actualRatio < expectedRatio) {
                    currentCounts[lastVmIndex]++;
                    return candidateVm;
                }
            }

            // Fallback: simple round-robin
            lastVmIndex = (lastVmIndex + 1) % getVmExecList().size();
            currentCounts[lastVmIndex]++;
            return getVmExecList().get(lastVmIndex);
        }
    }


private static void printDetailedResults(DatacenterBroker broker, List<Vm> vmList, 
                                       List<Cloudlet> cloudletList, double clock, Object config,String scenarioName) {
    
    // Get configuration details
    String configDetails = getConfigDetails(config);
    System.out.println("\n📊 CONFIGURATION SUMMARY:");
    System.out.println(configDetails);
    
    // Print cloudlet results table (first 20 cloudlets for readability)
    System.out.println("\n📋 CLOUDLET EXECUTION TABLE (First 20 cloudlets):");
    List<Cloudlet> finishedCloudlets = broker.getCloudletFinishedList();
    List<Cloudlet> sampleCloudlets = finishedCloudlets.subList(0, Math.min(20, finishedCloudlets.size()));
    new CloudletsTableBuilder(sampleCloudlets).build();

    // Performance metrics
    double avgFinish = cloudletList.stream()
            .mapToDouble(Cloudlet::getFinishTime)
            .average()
            .orElse(0.0);
    double maxFinish = cloudletList.stream()
            .mapToDouble(Cloudlet::getFinishTime)
            .max()
            .orElse(0.0);

    System.out.println("\n⏱️ PERFORMANCE METRICS:");
    System.out.printf("├─ Average Response Time: %.2f seconds%n", avgFinish);
    System.out.printf("├─ Maximum Response Time: %.2f seconds%n", maxFinish);
    System.out.printf("├─ Total Simulation Time: %.2f seconds%n", clock);
    System.out.printf("└─ Throughput: %.2f cloudlets/second%n", cloudletList.size() / clock);

    // VM utilization analysis
    System.out.println("\n🖥️ VM UTILIZATION ANALYSIS:");
    System.out.println("┌─────┬────────┬────────────┬─────────────┬──────────────┬────────────┬──────────┐");
    System.out.println("│ VM  │ Cores  │ Cloudlets  │ Avg CPU %   │ Max CPU %    │ Status     │ Fairness │");
    System.out.println("├─────┼────────┼────────────┼─────────────┼──────────────┼────────────┼──────────┤");
    
    double totalUtilization = 0;
    double maxUtilization = 0;
    double minUtilization = 100;
    int totalCloudlets = 0;
    int[] vmPes = getVmPesFromConfig(config);
    double expectedCloudletsPerVM = (double) cloudletList.size() / vmList.size();

    for (int i = 0; i < vmList.size(); i++) {
        Vm vm = vmList.get(i);
        double avgCpuUtil = vm.getCpuUtilizationStats().getMean() * 100;
        double maxCpuUtil = vm.getCpuUtilizationStats().getMax() * 100;
        int cloudletsExecuted = vm.getCloudletScheduler().getCloudletFinishedList().size();
        
        totalUtilization += avgCpuUtil;
        maxUtilization = Math.max(maxUtilization, avgCpuUtil);
        minUtilization = Math.min(minUtilization, avgCpuUtil);
        totalCloudlets += cloudletsExecuted;

        String status = getVmStatus(avgCpuUtil);
        double fairness = Math.abs(cloudletsExecuted - expectedCloudletsPerVM) / expectedCloudletsPerVM * 100;
        String fairnessIndicator = fairness < 10 ? "✅" : fairness < 25 ? "⚠️" : "❌";
        
        System.out.printf("│ %3d │ %6d │ %10d │ %10.2f%% │ %11.2f%% │ %-10s │ %-8s │%n",
            vm.getId(), vmPes[i], cloudletsExecuted, avgCpuUtil, maxCpuUtil, status, fairnessIndicator);
    }
    System.out.println("└─────┴────────┴────────────┴─────────────┴──────────────┴────────────┴──────────┘");

    double avgUtilization = totalUtilization / vmList.size();
    double imbalance = maxUtilization - minUtilization;
    
    System.out.println("\n📈 LOAD BALANCING EFFECTIVENESS:");
    System.out.println("┌─────────────────────────────┬─────────────┐");
    System.out.printf("│ Average VM Utilization      │ %10.2f%% │%n", avgUtilization);
    System.out.printf("│ Utilization Range           │ %10.2f%% │%n", imbalance);
    System.out.printf("│ Min Utilization             │ %10.2f%% │%n", minUtilization);
    System.out.printf("│ Max Utilization             │ %10.2f%% │%n", maxUtilization);
    System.out.printf("│ Total Cloudlets Processed   │ %10d  │%n", totalCloudlets);
    System.out.printf("│ Expected per VM (ideal)     │ %10.1f  │%n", expectedCloudletsPerVM);
    System.out.println("└─────────────────────────────┴─────────────┘");

    // Load distribution analysis
    System.out.println("\n⚖️ LOAD DISTRIBUTION ANALYSIS:");
    analyzeLoadDistribution(vmList, vmPes, cloudletList.size());
    
    // Weighted Round Robin specific analysis
    System.out.println("\n🔄 WEIGHTED ROUND ROBIN SPECIFIC ANALYSIS:");
    analyzeWeightedRoundRobinDistribution(vmList, vmPes);
    
    // Scenario-specific recommendations
    printWeightedRoundRobinRecommendations(config, avgFinish, imbalance, avgUtilization, vmList.size());
    writeResultsToCSV(broker, vmList, cloudletList, clock, config, scenarioName);

}

private static String getConfigDetails(Object config) {
    if (config instanceof SmallBusinessConfig) {
        return String.format(
            "├─ Hosts: %d (8 cores, 8GB RAM each)\n" +
            "├─ VMs: %d (2 large, 2 medium, 2 small)\n" +
            "├─ Cloudlets: %d (5,000 MI each)\n" +
            "├─ Algorithm: Weighted Round Robin\n" +
            "└─ Use Case: Small online store with light traffic",
            SmallBusinessConfig.HOSTS, SmallBusinessConfig.VMS, 
            SmallBusinessConfig.CLOUDLETS);
    } else if (config instanceof MediumEcommerceConfig) {
        return String.format(
            "├─ Hosts: %d (8 cores, 16GB RAM each)\n" +
            "├─ VMs: %d (2 large, 3 medium, 7 small)\n" +
            "├─ Cloudlets: %d (10,000 MI each)\n" +
            "├─ Algorithm: Weighted Round Robin\n" +
            "└─ Use Case: Established store with regular traffic",
            MediumEcommerceConfig.HOSTS, MediumEcommerceConfig.VMS, 
            MediumEcommerceConfig.CLOUDLETS);
    } else {
        return String.format(
            "├─ Hosts: %d (16 cores, 32GB RAM each)\n" +
            "├─ VMs: %d (4 large, 5 medium, 11 small)\n" +
            "├─ Cloudlets: %d (15,000 MI each)\n" +
            "├─ Algorithm: Weighted Round Robin\n" +
            "└─ Use Case: Major retailer during peak sales",
            LargeEnterpriseConfig.HOSTS, LargeEnterpriseConfig.VMS, 
            LargeEnterpriseConfig.CLOUDLETS);
    }
}

private static String getVmStatus(double utilization) {
    if (utilization < 30) return "UNDER";
    if (utilization < 70) return "OPTIMAL";
    if (utilization < 90) return "HIGH";
    return "OVERLOAD";
}

private static void analyzeLoadDistribution(List<Vm> vmList, int[] vmPes, int totalCloudlets) {
    int[] cloudletsBySize = new int[3]; // Large, Medium, Small
    int[] countBySize = new int[3];
    int[] capacityBySize = new int[3]; // Total cores per size
    
    for (int i = 0; i < vmList.size(); i++) {
        Vm vm = vmList.get(i);
        int cloudlets = vm.getCloudletScheduler().getCloudletFinishedList().size();
        
        if (vmPes[i] >= 4) { // Large
            cloudletsBySize[0] += cloudlets;
            countBySize[0]++;
            capacityBySize[0] += vmPes[i];
        } else if (vmPes[i] >= 2) { // Medium
            cloudletsBySize[1] += cloudlets;
            countBySize[1]++;
            capacityBySize[1] += vmPes[i];
        } else { // Small
            cloudletsBySize[2] += cloudlets;
            countBySize[2]++;
            capacityBySize[2] += vmPes[i];
        }
    }
    
    System.out.println("┌────────────┬──────────┬─────────────┬──────────────┬──────────────┐");
    System.out.println("│ VM Size    │ Count    │ Capacity    │ Cloudlets    │ Efficiency   │");
    System.out.println("├────────────┼──────────┼─────────────┼──────────────┼──────────────┤");
    
    for (int i = 0; i < 3; i++) {
        String sizeName = i == 0 ? "Large" : i == 1 ? "Medium" : "Small";
        double efficiency = capacityBySize[i] > 0 ? 
            (double) cloudletsBySize[i] / capacityBySize[i] : 0;
        
        System.out.printf("│ %-10s │ %8d │ %11d │ %12d │ %12.1f │%n",
            sizeName, countBySize[i], capacityBySize[i], 
            cloudletsBySize[i], efficiency);
    }
    System.out.println("└────────────┴──────────┴─────────────┴──────────────┴──────────────┘");
}

private static void analyzeWeightedRoundRobinDistribution(List<Vm> vmList, int[] vmPes) {
    int totalCores = 0;
    for (int cores : vmPes) {
        totalCores += cores;
    }
    
    // Calculate weighted distribution metrics
    double[] expectedWeighted = new double[vmList.size()];
    double totalWeight = 0;
    
    // Calculate weights based on CPU cores
    for (int i = 0; i < vmPes.length; i++) {
        expectedWeighted[i] = vmPes[i];
        totalWeight += vmPes[i];
    }
    
    // Normalize weights
    for (int i = 0; i < expectedWeighted.length; i++) {
        expectedWeighted[i] = expectedWeighted[i] / totalWeight * getTotalCloudlets(vmList);
    }
    
    System.out.println("┌─────────────────────────────┬─────────────┐");
    System.out.printf("│ Total CPU Cores Available   │ %10d  │%n", totalCores);
    System.out.printf("│ Number of VMs               │ %10d  │%n", vmList.size());
    
    // Calculate weighted distribution fairness
    double maxDeviation = 0;
    double totalDeviation = 0;
    
    for (int i = 0; i < vmList.size(); i++) {
        Vm vm = vmList.get(i);
        int actual = vm.getCloudletScheduler().getCloudletFinishedList().size();
        double deviation = Math.abs(actual - expectedWeighted[i]) / expectedWeighted[i] * 100;
        maxDeviation = Math.max(maxDeviation, deviation);
        totalDeviation += deviation;
    }
    
    double avgDeviation = totalDeviation / vmList.size();
    
    System.out.printf("│ Max Distribution Deviation  │ %10.1f%% │%n", maxDeviation);
    System.out.printf("│ Avg Distribution Deviation  │ %10.1f%% │%n", avgDeviation);
    
    if (maxDeviation < 15) {
        System.out.printf("│ Distribution Quality        │ %10s  │%n", "EXCELLENT ✅");
    } else if (maxDeviation < 30) {
        System.out.printf("│ Distribution Quality        │ %10s  │%n", "GOOD ⚠️");
    } else {
        System.out.printf("│ Distribution Quality        │ %10s  │%n", "POOR ❌");
    }
    System.out.println("└─────────────────────────────┴─────────────┘");
    
    System.out.println("\n💡 WEIGHTED ROUND ROBIN CHARACTERISTICS:");
    System.out.println("├─ ✅ Capacity-aware distribution based on VM size");
    System.out.println("├─ ✅ Better resource utilization than simple Round Robin");
    System.out.println("├─ ⚠️  More complex but fairer for heterogeneous environments");
    System.out.println("└─ 💡 Ideal for mixed VM size infrastructures");
}

private static void printWeightedRoundRobinRecommendations(Object config, double avgResponse, double imbalance, double avgUtilization, int vmCount) {
    System.out.println("\n💡 RECOMMENDATIONS:");
    
    if (config instanceof SmallBusinessConfig) {
        if (avgResponse < 10) {
            System.out.println("✅ Excellent response time for small business");
        }
        if (imbalance < 30) {
            System.out.println("✅ Good load distribution across VMs");
        }
        System.out.println("💡 Weighted Round Robin provides optimal performance for small heterogeneous environments");
    }
    else if (config instanceof MediumEcommerceConfig) {
        if (avgResponse < 25) {
            System.out.println("✅ Good response time for e-commerce traffic");
        }
        if (imbalance < 25) {
            System.out.println("✅ Well-balanced load distribution");
        }
        System.out.println("💡 Weighted Round Robin effectively handles mixed VM workloads");
    }
    else if (config instanceof LargeEnterpriseConfig) {
        if (avgResponse < 40) {
            System.out.println("✅ Acceptable response time for enterprise peak load");
        } else {
            System.out.println("⚠️  Consider optimizing VM weights for better performance");
        }
        if (imbalance < 20) {
            System.out.println("✅ Excellent load balancing for complex infrastructure");
        }
        System.out.println("💡 Weighted Round Robin is well-suited for large heterogeneous environments");
    }
    
    // General Weighted Round Robin recommendations
    if (imbalance > 40) {
        System.out.println("⚠️  WARNING: High imbalance detected - check weight calculations");
        System.out.println("💡 SUGGESTION: Verify VM weights are proportional to actual capacity");
    } else if (imbalance > 25) {
        System.out.println("⚠️  Moderate imbalance - consider fine-tuning weights");
        System.out.println("💡 SUGGESTION: Adjust weights based on actual performance metrics");
    } else {
        System.out.println("✅ Weighted Round Robin performing optimally for current configuration");
    }
    
    if (avgUtilization < 50) {
        System.out.println("💡 OPPORTUNITY: Could increase load or reduce infrastructure for cost savings");
    } else if (avgUtilization > 85) {
        System.out.println("🚨 ALERT: High utilization - consider scaling up or optimizing workloads");
    }
}

private static int getTotalCloudlets(List<Vm> vmList) {
    int total = 0;
    for (Vm vm : vmList) {
        total += vm.getCloudletScheduler().getCloudletFinishedList().size();
    }
    return total;
}

private static int[] getVmPesFromConfig(Object config) {
    if (config instanceof SmallBusinessConfig) return SmallBusinessConfig.VM_PES;
    if (config instanceof MediumEcommerceConfig) return MediumEcommerceConfig.VM_PES;
    if (config instanceof LargeEnterpriseConfig) return LargeEnterpriseConfig.VM_PES;
    return new int[0];
}



// Add this method to your WeightedRoundRobinEcommerce2 class
private static void writeResultsToCSV(DatacenterBroker broker, List<Vm> vmList, 
                                    List<Cloudlet> cloudletList, double clock, 
                                    Object config, String scenarioName) {
    try {
        String timestamp = new SimpleDateFormat("yyyyMMdd_HHmmss").format(new Date());
        String filename = "WRR_Results_" + scenarioName.replaceAll("[^a-zA-Z0-9]", "_") + "_" + timestamp + ".csv";
        
        FileWriter writer = new FileWriter(filename);
        
        // Write Performance Metrics section
        writer.append("SECTION,PERFORMANCE_METRICS\n");
        
        double avgFinish = cloudletList.stream()
                .mapToDouble(Cloudlet::getFinishTime)
                .average()
                .orElse(0.0);
        double maxFinish = cloudletList.stream()
                .mapToDouble(Cloudlet::getFinishTime)
                .max()
                .orElse(0.0);
        double throughput = cloudletList.size() / clock;
        
        writer.append("Average_Response_Time,").append(String.valueOf(avgFinish)).append("\n");
        writer.append("Maximum_Response_Time,").append(String.valueOf(maxFinish)).append("\n");
        writer.append("Total_Simulation_Time,").append(String.valueOf(clock)).append("\n");
        writer.append("Throughput,").append(String.valueOf(throughput)).append("\n");
        writer.append("Total_Cloudlets,").append(String.valueOf(cloudletList.size())).append("\n");
        
        // Write VM Utilization section
        writer.append("\nSECTION,VM_UTILIZATION\n");
        writer.append("VM_ID,VM_Cores,Cloudlets_Executed,Avg_CPU_Utilization,Max_CPU_Utilization,VM_Status\n");
        
        int[] vmPes = getVmPesFromConfig(config);
        for (int i = 0; i < vmList.size(); i++) {
            Vm vm = vmList.get(i);
            double avgCpuUtil = vm.getCpuUtilizationStats().getMean() * 100;
            double maxCpuUtil = vm.getCpuUtilizationStats().getMax() * 100;
            int cloudletsExecuted = vm.getCloudletScheduler().getCloudletFinishedList().size();
            String status = getVmStatus(avgCpuUtil);
            
            writer.append(String.valueOf(vm.getId())).append(",");
            writer.append(String.valueOf(vmPes[i])).append(",");
            writer.append(String.valueOf(cloudletsExecuted)).append(",");
            writer.append(String.valueOf(avgCpuUtil)).append(",");
            writer.append(String.valueOf(maxCpuUtil)).append(",");
            writer.append(status).append("\n");
        }
        
        // Write Load Distribution Analysis section
        writer.append("\nSECTION,LOAD_DISTRIBUTION_ANALYSIS\n");
        writer.append("VM_Size,Count,Capacity,Cloudlets,Efficiency\n");
        
        int[] cloudletsBySize = new int[3]; // Large, Medium, Small
        int[] countBySize = new int[3];
        int[] capacityBySize = new int[3];
        
        for (int i = 0; i < vmList.size(); i++) {
            Vm vm = vmList.get(i);
            int cloudlets = vm.getCloudletScheduler().getCloudletFinishedList().size();
            
            if (vmPes[i] >= 4) { // Large
                cloudletsBySize[0] += cloudlets;
                countBySize[0]++;
                capacityBySize[0] += vmPes[i];
            } else if (vmPes[i] >= 2) { // Medium
                cloudletsBySize[1] += cloudlets;
                countBySize[1]++;
                capacityBySize[1] += vmPes[i];
            } else { // Small
                cloudletsBySize[2] += cloudlets;
                countBySize[2]++;
                capacityBySize[2] += vmPes[i];
            }
        }
        
        String[] sizeNames = {"Large", "Medium", "Small"};
        for (int i = 0; i < 3; i++) {
            double efficiency = capacityBySize[i] > 0 ? 
                (double) cloudletsBySize[i] / capacityBySize[i] : 0;
            
            writer.append(sizeNames[i]).append(",");
            writer.append(String.valueOf(countBySize[i])).append(",");
            writer.append(String.valueOf(capacityBySize[i])).append(",");
            writer.append(String.valueOf(cloudletsBySize[i])).append(",");
            writer.append(String.valueOf(efficiency)).append("\n");
        }
        
        // Write Weighted Round Robin Analysis section
        writer.append("\nSECTION,WEIGHTED_ROUND_ROBIN_ANALYSIS\n");
        
        int totalCores = 0;
        for (int cores : vmPes) {
            totalCores += cores;
        }
        
        double totalWeight = 0;
        for (int i = 0; i < vmPes.length; i++) {
            totalWeight += vmPes[i];
        }
        
        double[] expectedWeighted = new double[vmList.size()];
        for (int i = 0; i < vmPes.length; i++) {
            expectedWeighted[i] = vmPes[i] / totalWeight * getTotalCloudlets(vmList);
        }
        
        double maxDeviation = 0;
        double totalDeviation = 0;
        
        for (int i = 0; i < vmList.size(); i++) {
            Vm vm = vmList.get(i);
            int actual = vm.getCloudletScheduler().getCloudletFinishedList().size();
            double deviation = Math.abs(actual - expectedWeighted[i]) / expectedWeighted[i] * 100;
            maxDeviation = Math.max(maxDeviation, deviation);
            totalDeviation += deviation;
        }
        
        double avgDeviation = totalDeviation / vmList.size();
        
        writer.append("Total_CPU_Cores,").append(String.valueOf(totalCores)).append("\n");
        writer.append("Number_of_VMs,").append(String.valueOf(vmList.size())).append("\n");
        writer.append("Max_Distribution_Deviation,").append(String.valueOf(maxDeviation)).append("\n");
        writer.append("Avg_Distribution_Deviation,").append(String.valueOf(avgDeviation)).append("\n");
        
        // Write Summary Statistics
        writer.append("\nSECTION,SUMMARY_STATISTICS\n");
        
        double totalUtilization = 0;
        double maxUtilization = 0;
        double minUtilization = 100;
        
        for (Vm vm : vmList) {
            double avgCpuUtil = vm.getCpuUtilizationStats().getMean() * 100;
            totalUtilization += avgCpuUtil;
            maxUtilization = Math.max(maxUtilization, avgCpuUtil);
            minUtilization = Math.min(minUtilization, avgCpuUtil);
        }
        
        double avgUtilization = totalUtilization / vmList.size();
        double imbalance = maxUtilization - minUtilization;
        
        writer.append("Average_VM_Utilization,").append(String.valueOf(avgUtilization)).append("\n");
        writer.append("Utilization_Range,").append(String.valueOf(imbalance)).append("\n");
        writer.append("Min_Utilization,").append(String.valueOf(minUtilization)).append("\n");
        writer.append("Max_Utilization,").append(String.valueOf(maxUtilization)).append("\n");
        writer.append("Scenario_Name,").append(scenarioName).append("\n");
        writer.append("Algorithm,").append("Weighted_Round_Robin").append("\n");
        
        writer.flush();
        writer.close();
        
        System.out.println("✅ Results saved to: " + filename);
        
    } catch (IOException e) {
        System.err.println("❌ Error writing CSV file: " + e.getMessage());
    }
}

 }
