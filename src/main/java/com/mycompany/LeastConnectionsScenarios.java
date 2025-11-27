package com.mycompany;

import org.cloudsimplus.brokers.DatacenterBrokerSimple;
import org.cloudsimplus.builders.tables.CloudletsTableBuilder;
import org.cloudsimplus.cloudlets.Cloudlet;
import org.cloudsimplus.cloudlets.CloudletSimple;
import org.cloudsimplus.core.CloudSimPlus;
import org.cloudsimplus.datacenters.Datacenter;
import org.cloudsimplus.datacenters.DatacenterSimple;
import org.cloudsimplus.distributions.ContinuousDistribution;
import org.cloudsimplus.distributions.UniformDistr;
import org.cloudsimplus.hosts.Host;
import org.cloudsimplus.hosts.HostSimple;
import org.cloudsimplus.power.models.PowerModelHostSimple;
import org.cloudsimplus.provisioners.ResourceProvisionerSimple;
import org.cloudsimplus.resources.Pe;
import org.cloudsimplus.resources.PeSimple;
import org.cloudsimplus.schedulers.cloudlet.CloudletSchedulerSpaceShared;
import org.cloudsimplus.schedulers.vm.VmSchedulerTimeShared;
import org.cloudsimplus.util.Log;
import org.cloudsimplus.utilizationmodels.UtilizationModelDynamic;
import org.cloudsimplus.vms.Vm;
import org.cloudsimplus.vms.VmSimple;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Run multiple scenarios of Least-Connections load balancing and export all
 * results to CSVs with a 'scenario' column.
 */
public class LeastConnectionsScenarios {

    // ---------- Scenario configuration holder ----------
    private static class ScenarioConfig {
        final String name;

        final int HOSTS;
        final int HOST_PES;
        final long HOST_RAM;
        final long HOST_BW;
        final long HOST_STORAGE;
        final double HOST_MAX_POWER;
        final double HOST_STATIC_POWER;

        final int VMS;
        final int VM_PES;
        final long VM_RAM;
        final long VM_BW;
        final long VM_STORAGE;

        final int CLOUDLETS;
        final int CLOUDLET_PES;
        final long CLOUDLET_LENGTH;

        ScenarioConfig(
                String name,
                int HOSTS, int HOST_PES, long HOST_RAM, long HOST_BW, long HOST_STORAGE,
                double HOST_MAX_POWER, double HOST_STATIC_POWER,
                int VMS, int VM_PES, long VM_RAM, long VM_BW, long VM_STORAGE,
                int CLOUDLETS, int CLOUDLET_PES, long CLOUDLET_LENGTH) {
            this.name = name;
            this.HOSTS = HOSTS;
            this.HOST_PES = HOST_PES;
            this.HOST_RAM = HOST_RAM;
            this.HOST_BW = HOST_BW;
            this.HOST_STORAGE = HOST_STORAGE;
            this.HOST_MAX_POWER = HOST_MAX_POWER;
            this.HOST_STATIC_POWER = HOST_STATIC_POWER;
            this.VMS = VMS;
            this.VM_PES = VM_PES;
            this.VM_RAM = VM_RAM;
            this.VM_BW = VM_BW;
            this.VM_STORAGE = VM_STORAGE;
            this.CLOUDLETS = CLOUDLETS;
            this.CLOUDLET_PES = CLOUDLET_PES;
            this.CLOUDLET_LENGTH = CLOUDLET_LENGTH;
        }
    }

    // ---------- Rows for CSV export ----------
    private static class CloudletRow {
        String scenario;
        long cloudletId;
        long vmId;
        double arrival;
        double start;
        double finish;
        double response;
    }

    private static class VmRow {
        String scenario;
        long vmId;
        int finishedCloudlets;
    }

    public static void main(String[] args) throws IOException {
        Log.setLevel(ch.qos.logback.classic.Level.WARN);

        // === Define your scenarios here ===
        List<ScenarioConfig> scenarios = List.of(
                // S1: your original config
                new ScenarioConfig(
                        "Small_Business",
                        2, 8, 8192, 10000, 1_000_000,
                        1000, 100,
                        6, 4, 4096, 1000, 10_000,
                        30, 1, 5_000),
                // S2: high load (more cloudlets)
                new ScenarioConfig(
                        "Medium_E-commerce",
                        4, 8, 16384, 10000, 1_000_000,
                        1000, 100,
                        8, 4, 4096, 1000, 10_000,
                        80, 1, 10_000),
                // S3: more VMs (overprovisioned compute)
                new ScenarioConfig(
                        "Large_Enterprise",
                        8, 16, 32768, 10000, 1_000_000,
                        1000, 100,
                        20, 8, 16384, 1000, 10_000,
                        500, 1, 15_000));

        List<CloudletRow> allCloudletRows = new ArrayList<>();
        List<VmRow> allVmRows = new ArrayList<>();

        for (ScenarioConfig cfg : scenarios) {
            System.out.println("\n==============================");
            System.out.println("Running scenario: " + cfg.name);
            System.out.println("==============================");

            runScenario(cfg, allCloudletRows, allVmRows);
        }

        exportCloudletMetricsCsv(allCloudletRows, "scenarios_cloudlets.csv");
        exportVmMetricsCsv(allVmRows, "scenarios_vms.csv");

        System.out.println("\nCSV files generated:");
        System.out.println("  -> scenarios_cloudlets.csv");
        System.out.println("  -> scenarios_vms.csv");
    }

    // ---------- Run one scenario ----------
    private static void runScenario(
            ScenarioConfig cfg,
            List<CloudletRow> allCloudletRows,
            List<VmRow> allVmRows) {
        CloudSimPlus simulation = new CloudSimPlus();
        ContinuousDistribution random = new UniformDistr();

        Datacenter datacenter = createDatacenter(simulation, cfg);
        LeastConnectionsBroker broker = new LeastConnectionsBroker(simulation);

        List<Vm> vmList = createVmList(cfg);
        List<Cloudlet> cloudletList = createCloudletList(cfg, random);

        broker.submitVmList(vmList);
        broker.submitCloudletList(cloudletList);

        simulation.start();

        // Optional: show table for each scenario
        new CloudletsTableBuilder(broker.getCloudletFinishedList()).build();

        double avgResponseTime = broker.getCloudletFinishedList().stream()
                .mapToDouble(Cloudlet::getFinishTime)
                .average()
                .orElse(0.0);

        System.out.printf("Scenario %s - Avg response time: %.2f s%n",
                cfg.name, avgResponseTime);

        // Collect rows for CSVs
        collectCloudletRows(cfg, broker.getCloudletFinishedList(), allCloudletRows);
        collectVmRows(cfg, vmList, allVmRows);
    }

    // ---------- CloudSim building helpers ----------
    private static Datacenter createDatacenter(CloudSimPlus simulation, ScenarioConfig cfg) {
        List<Host> hostList = new ArrayList<>(cfg.HOSTS);
        for (int i = 0; i < cfg.HOSTS; i++) {
            hostList.add(createHost(cfg));
        }
        return new DatacenterSimple(simulation, hostList);
    }

    private static Host createHost(ScenarioConfig cfg) {
        List<Pe> peList = new ArrayList<>(cfg.HOST_PES);
        for (int i = 0; i < cfg.HOST_PES; i++) {
            peList.add(new PeSimple(1000)); // 1000 MIPS per PE
        }

        return ((Host) new HostSimple(cfg.HOST_RAM, cfg.HOST_BW, cfg.HOST_STORAGE, peList)
                .setPowerModel(new PowerModelHostSimple(cfg.HOST_MAX_POWER, cfg.HOST_STATIC_POWER)))
                .setRamProvisioner(new ResourceProvisionerSimple())
                .setBwProvisioner(new ResourceProvisionerSimple())
                .setVmScheduler(new VmSchedulerTimeShared());
    }

    private static List<Vm> createVmList(ScenarioConfig cfg) {
        List<Vm> list = new ArrayList<>(cfg.VMS);
        for (int i = 0; i < cfg.VMS; i++) {
            Vm vm = new VmSimple(1000, cfg.VM_PES)
                    .setRam(cfg.VM_RAM)
                    .setBw(cfg.VM_BW)
                    .setSize(cfg.VM_STORAGE)
                    .setCloudletScheduler(new CloudletSchedulerSpaceShared());
            list.add(vm);
        }
        return list;
    }

    private static List<Cloudlet> createCloudletList(ScenarioConfig cfg, ContinuousDistribution random) {
        List<Cloudlet> list = new ArrayList<>(cfg.CLOUDLETS);
        double maxRamUtilPerCloudlet = 1.0 / cfg.VM_PES; // like before

        for (int i = 0; i < cfg.CLOUDLETS; i++) {
            double cpuUtilFraction = 0.5 + 0.5 * random.sample(); // 0.5–1.0
            double ramUtilFraction = maxRamUtilPerCloudlet * random.sample(); // 0–(1/VM_PES)

            Cloudlet cloudlet = new CloudletSimple(cfg.CLOUDLET_LENGTH, cfg.CLOUDLET_PES)
                    .setFileSize(1024)
                    .setOutputSize(1024)
                    .setUtilizationModelCpu(new UtilizationModelDynamic(cpuUtilFraction))
                    .setUtilizationModelRam(new UtilizationModelDynamic(ramUtilFraction));

            list.add(cloudlet);
        }

        return list;
    }

    // ---------- Least Connections Broker (with counters) ----------
    private static class LeastConnectionsBroker extends DatacenterBrokerSimple {
        // keep track of how many cloudlets we have *assigned* to each VM
        private final Map<Vm, Integer> vmConnectionCount = new HashMap<>();

        public LeastConnectionsBroker(final CloudSimPlus simulation) {
            super(simulation);
        }

        @Override
        protected Vm defaultVmMapper(final Cloudlet cloudlet) {
            if (getVmExecList().isEmpty()) {
                return Vm.NULL;
            }

            // Ensure every VM in the list has an entry in the map
            getVmExecList().forEach(vm -> vmConnectionCount.putIfAbsent(vm, 0));

            // Select the VM with the smallest assigned count
            Vm selected = getVmExecList().stream()
                    .min(Comparator.comparingInt(vm -> vmConnectionCount.get(vm)))
                    .orElse(Vm.NULL);

            if (selected != Vm.NULL) {
                vmConnectionCount.merge(selected, 1, Integer::sum);
            }

            return selected;
        }
    }

    // ---------- Collect metrics into rows ----------
    private static void collectCloudletRows(
            ScenarioConfig cfg,
            List<Cloudlet> finishedCloudlets,
            List<CloudletRow> allRows) {
        // Sort by cloudlet ID for nicer output
        finishedCloudlets.sort(Comparator.comparingLong(Cloudlet::getId));

        for (Cloudlet c : finishedCloudlets) {
            CloudletRow row = new CloudletRow();
            row.scenario = cfg.name;
            row.cloudletId = c.getId();
            row.vmId = c.getVm().getId();
            row.arrival = c.getArrivalTime();
            row.start = c.getExecStartTime();
            row.finish = c.getFinishTime();
            row.response = row.finish - row.arrival;
            allRows.add(row);
        }
    }

    private static void collectVmRows(
            ScenarioConfig cfg,
            List<Vm> vmList,
            List<VmRow> allRows) {
        for (Vm vm : vmList) {
            VmRow row = new VmRow();
            row.scenario = cfg.name;
            row.vmId = vm.getId();
            row.finishedCloudlets = vm.getCloudletScheduler().getCloudletFinishedList().size();
            allRows.add(row);
        }
    }

    // ---------- CSV export ----------
    private static void exportCloudletMetricsCsv(List<CloudletRow> rows, String filename) throws IOException {
        Path path = Path.of(filename);
        try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(path))) {
            out.println("scenario,cloudletId,vmId,arrivalTime,execStartTime,finishTime,responseTime");
            for (CloudletRow r : rows) {
                out.printf(Locale.US,
                        "%s,%d,%d,%.4f,%.4f,%.4f,%.4f%n",
                        r.scenario,
                        r.cloudletId,
                        r.vmId,
                        r.arrival,
                        r.start,
                        r.finish,
                        r.response);
            }
        }
    }

    private static void exportVmMetricsCsv(List<VmRow> rows, String filename) throws IOException {
        Path path = Path.of(filename);
        try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(path))) {
            out.println("scenario,vmId,finishedCloudlets");
            for (VmRow r : rows) {
                out.printf(Locale.US,
                        "%s,%d,%d%n",
                        r.scenario,
                        r.vmId,
                        r.finishedCloudlets);
            }
        }
    }
}