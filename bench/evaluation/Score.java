import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.io.*;
import java.util.*;

/** Offline result checks. No timer, model, network or dependency on the Burr runtime. */
public final class Score {
    static void require(boolean ok, String detail) {
        if (!ok) throw new IllegalArgumentException(detail);
    }
    static void validKey(String s) {
        require(s.matches("[A-Za-z0-9._-]+"), "Expected a nonempty, non-sensitive key");
    }
    static long positive(String s) {
        long v = Long.parseLong(s);
        require(v > 0, "Count or duration must be positive");
        return v;
    }
    static BufferedReader open(String name, String header) throws IOException {
        BufferedReader r = Files.newBufferedReader(Path.of(name), StandardCharsets.UTF_8);
        if (!header.equals(r.readLine())) {
            r.close();
            throw new IllegalArgumentException("TSV header must equal " + header);
        }
        return r;
    }
    static String[] columns(String line, int n) {
        String[] c = line.split("\\t", -1);
        require(c.length == n, "Expected " + n + " columns");
        return c;
    }
    static int[] ids(String s) {
        if (s.equals("-")) return new int[0];
        String[] fields = s.split(" ", -1);
        int[] v = new int[fields.length];
        for (int i=0; i<v.length; i++) {
            v[i]=Integer.parseInt(fields[i]);
            require(v[i] >= 0, "Negative token ID");
        }
        return v;
    }
    // A fixed plan prevents two adapters from dropping the same difficult case.
    static void exact(String plan, String baseline, String proposed) throws IOException {
        String header="case\tinput_sha256\tids";
        Set<String> seen = new HashSet<>();
        try (BufferedReader p=open(plan,"case\tinput_sha256");
             BufferedReader a=open(baseline,header);
             BufferedReader b=open(proposed,header)) {
            String row;
            while ((row=p.readLine())!=null) {
                String[] target=columns(row,2);
                String key=target[0];
                validKey(key);
                require(seen.add(key), "Repeated case " + key);
                require(target[1].matches("[0-9a-f]{64}"), "Bad input digest " + key);
                String ar=a.readLine(), br=b.readLine();
                require(ar!=null && br!=null, "Missing row for " + key);
                String[] x=columns(ar,3), y=columns(br,3);
                for (int i=0; i<2; i++)
                    require(target[i].equals(x[i]) && target[i].equals(y[i]), "Wrong order, input or policy at " + key);
                int[] u=ids(x[2]), v=ids(y[2]);
                int first=Arrays.mismatch(u,v);
                require(first<0, "Mismatch case=" + key + " index=" + first + " lengths=" + u.length + "/" + v.length);
            }
            require(!seen.isEmpty() && a.readLine()==null && b.readLine()==null, "Empty plan or extra output rows");
        }
        System.out.printf("Matched every ID on %d planned cases. Check reference provenance and control semantics separately.%n",seen.size());
    }
    static double median(double[] values) {
        Arrays.sort(values);
        int n=values.length;
        return 0.5*(values[(n-1)/2]+values[n/2]);
    }
    static void pairs(String file, int planned) throws IOException {
        require(planned>=2 && planned<=10000,"Expected 2 to 10000 blocks");
        double[] ratio=new double[planned], delta=new double[planned];
        String cell=null;
        int n=0;
        try(BufferedReader r=open(file,"cell_sha256\tblock\torder\tops\tns1\tns2\tns3\tns4")) {
            String line;
            while ((line=r.readLine())!=null) {
                require(n<planned,"Extra block");
                String[] f=columns(line,8);
                if(cell==null) cell=f[0];
                require(cell.matches("[0-9a-f]{64}") && cell.equals(f[0]), "Mixed or invalid comparison manifest");
                require(positive(f[1])==n+1,"Wrong block order");
                require(f[2].equals("ABBA") || f[2].equals("BAAB"), "Expected ABBA or BAAB");
                double ops=positive(f[3]);
                double outside=(positive(f[4])*0.5+positive(f[7])*0.5)/ops;
                double inside=(positive(f[5])*0.5+positive(f[6])*0.5)/ops;
                double a=f[2].equals("ABBA") ? outside:inside;
                double b=f[2].equals("ABBA") ? inside:outside;
                ratio[n]=a/b;
                delta[n]=(a-b)/1000;
                n++;
            }
        }
        require(n==planned,"Incomplete set of valid blocks");
        System.out.printf(Locale.ROOT,"blocks=%d median_A_over_B=%.5f median_us_saved_per_op=%.3f%n",
            n,median(ratio),median(delta));
        if(n<10) {
            System.out.println("Descriptive only. Less than ten blocks.");
            return;
        }
        Random rng = new Random(16122026L);
        double[] sample = new double[n], boot = new double[10000];
        for(int j=0;j<boot.length;j++) {
            for(int i=0;i<n;i++) sample[i]=ratio[rng.nextInt(n)];
            boot[j]=median(sample);
        }
        Arrays.sort(boot);
        System.out.printf(Locale.ROOT,"95%% block bootstrap interval for ratio [%.5f, %.5f]. Check drift and independent replication.%n",boot[249],boot[9749]);
    }
    static class Totals {
        long docs,bytes,llama,ordinary,superword;
        void add(long b, long l, long o, long s) {
            docs++;
            bytes=Math.addExact(bytes,b);
            llama=Math.addExact(llama,l);
            ordinary=Math.addExact(ordinary,o);
            superword=Math.addExact(superword,s);
        }
        void print(String label) {
            System.out.printf(Locale.ROOT,"%s\t%d\t%d\t%.4f\t%.4f\t%.4f\t%.2f\t%.2f%n",
                label,docs,bytes,(double)bytes/llama,(double)bytes/ordinary,(double)bytes/superword,
                100.0*(1.0-(double)superword/ordinary),100.0*(1.0-(double)superword/llama));
        }
    }
    static void vocab(String file,long planned) throws IOException {
        var totals=new TreeMap<String,Totals>();
        Totals all=new Totals();
        Set<String> seen=new HashSet<>();
        try(BufferedReader r=open(file,"domain\tdocument\tutf8_bytes\tllama_ids\tbpe_ids\tsuper_ids\tall_lossless")) {
            String line;
            while ((line=r.readLine())!=null) {
                String[] f=columns(line,7);
                validKey(f[0]); validKey(f[1]);
                require(!f[0].equals("TOTAL") && seen.add(f[1]),"Reserved domain or duplicate document");
                require(f[6].equals("yes"),"Round-trip failure or missing verification at " + f[1]);
                long b=positive(f[2]), l=positive(f[3]), o=positive(f[4]), s=positive(f[5]);
                all.add(b,l,o,s);
                totals.computeIfAbsent(f[0], k->new Totals()).add(b,l,o,s);
            }
        }
        require(all.docs==planned && all.docs>0,"Incomplete or empty held-out set");
        System.out.println("domain\tdocuments\tutf8_bytes\tllama_bytes_per_id\tbpe_bytes_per_id\tsuper_bytes_per_id\tpct_fewer_than_bpe\tpct_fewer_than_llama");
        totals.forEach((key,value)->value.print(key));
        all.print("TOTAL");
    }
    public static void main(String... args) throws Exception {
        if(args.length==4 && args[0].equals("exact")) exact(args[1],args[2],args[3]);
        else if(args.length==3 && args[0].equals("pairs")) pairs(args[1],Integer.parseInt(args[2]));
        else if(args.length==3 && args[0].equals("vocab")) vocab(args[1],positive(args[2]));
        else throw new IllegalArgumentException("Use exact PLAN REF CANDIDATE, pairs TSV BLOCKS, or vocab TSV DOCUMENTS");
    }
}
