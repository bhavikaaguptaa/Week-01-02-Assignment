import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.stream.Collectors;

public class HashTableProblemsDemo {

    public static void main(String[] args) {
        System.out.println("===== HASH TABLE PROBLEMS DEMO =====\n");

        demoUsernameChecker();
        demoFlashSaleInventory();
        demoDNSCache();
        demoPlagiarismDetector();
        demoAnalyticsDashboard();
        demoRateLimiter();
        demoAutocomplete();
        demoParkingLot();
        demoFinancialTransactions();
        demoMultiLevelCache();
    }

    // =========================================================
    // Problem 1: Social Media Username Availability Checker
    // =========================================================
    static class UsernameAvailabilityChecker {
        private final ConcurrentHashMap<String, Integer> usernameToUserId = new ConcurrentHashMap<>();
        private final ConcurrentHashMap<String, AtomicInteger> attemptFrequency = new ConcurrentHashMap<>();

        public void registerUsername(String username, int userId) {
            usernameToUserId.put(username.toLowerCase(), userId);
        }

        public boolean checkAvailability(String username) {
            username = username.toLowerCase();
            attemptFrequency.computeIfAbsent(username, k -> new AtomicInteger(0)).incrementAndGet();
            return !usernameToUserId.containsKey(username);
        }

        public List<String> suggestAlternatives(String username) {
            username = username.toLowerCase();
            List<String> suggestions = new ArrayList<>();
            String base = username.replace("_", "."); // one variation

            String[] candidates = {
                    username + "1",
                    username + "2",
                    base,
                    username + "_official",
                    username + "123"
            };

            for (String candidate : candidates) {
                if (!usernameToUserId.containsKey(candidate)) {
                    suggestions.add(candidate);
                }
            }
            return suggestions;
        }

        public String getMostAttempted() {
            return attemptFrequency.entrySet()
                    .stream()
                    .max(Comparator.comparingInt(e -> e.getValue().get()))
                    .map(e -> e.getKey() + " (" + e.getValue().get() + " attempts)")
                    .orElse("No attempts yet");
        }
    }

    static void demoUsernameChecker() {
        System.out.println("---- Problem 1: Username Availability Checker ----");
        UsernameAvailabilityChecker checker = new UsernameAvailabilityChecker();
        checker.registerUsername("john_doe", 101);
        checker.registerUsername("admin", 1);

        System.out.println("checkAvailability(\"john_doe\") -> " + checker.checkAvailability("john_doe"));
        System.out.println("checkAvailability(\"jane_smith\") -> " + checker.checkAvailability("jane_smith"));
        System.out.println("suggestAlternatives(\"john_doe\") -> " + checker.suggestAlternatives("john_doe"));

        for (int i = 0; i < 5; i++) checker.checkAvailability("admin");
        for (int i = 0; i < 2; i++) checker.checkAvailability("john_doe");

        System.out.println("getMostAttempted() -> " + checker.getMostAttempted());
        System.out.println();
    }

    // =========================================================
    // Problem 2: E-commerce Flash Sale Inventory Manager
    // =========================================================
    static class FlashSaleInventoryManager {
        static class ProductInventory {
            AtomicInteger stock;
            ConcurrentLinkedQueue<Integer> waitingList = new ConcurrentLinkedQueue<>();

            ProductInventory(int stock) {
                this.stock = new AtomicInteger(stock);
            }
        }

        private final ConcurrentHashMap<String, ProductInventory> inventoryMap = new ConcurrentHashMap<>();

        public void addProduct(String productId, int stock) {
            inventoryMap.put(productId, new ProductInventory(stock));
        }

        public String checkStock(String productId) {
            ProductInventory product = inventoryMap.get(productId);
            if (product == null) return "Product not found";
            return product.stock.get() + " units available";
        }

        public String purchaseItem(String productId, int userId) {
            ProductInventory product = inventoryMap.get(productId);
            if (product == null) return "Product not found";

            while (true) {
                int current = product.stock.get();
                if (current <= 0) {
                    product.waitingList.add(userId);
                    return "Added to waiting list, position #" + product.waitingList.size();
                }
                if (product.stock.compareAndSet(current, current - 1)) {
                    return "Success, " + (current - 1) + " units remaining";
                }
            }
        }
    }

    static void demoFlashSaleInventory() {
        System.out.println("---- Problem 2: Flash Sale Inventory Manager ----");
        FlashSaleInventoryManager manager = new FlashSaleInventoryManager();
        manager.addProduct("IPHONE15_256GB", 3);

        System.out.println("checkStock -> " + manager.checkStock("IPHONE15_256GB"));
        System.out.println("purchaseItem(user=12345) -> " + manager.purchaseItem("IPHONE15_256GB", 12345));
        System.out.println("purchaseItem(user=67890) -> " + manager.purchaseItem("IPHONE15_256GB", 67890));
        System.out.println("purchaseItem(user=11111) -> " + manager.purchaseItem("IPHONE15_256GB", 11111));
        System.out.println("purchaseItem(user=99999) -> " + manager.purchaseItem("IPHONE15_256GB", 99999));
        System.out.println();
    }

    // =========================================================
    // Problem 3: DNS Cache with TTL + LRU
    // =========================================================
    static class DNSCache {
        static class DNSEntry {
            String domain;
            String ipAddress;
            long expiryTime;

            DNSEntry(String domain, String ipAddress, long ttlSeconds) {
                this.domain = domain;
                this.ipAddress = ipAddress;
                this.expiryTime = System.currentTimeMillis() + ttlSeconds * 1000;
            }

            boolean isExpired() {
                return System.currentTimeMillis() > expiryTime;
            }
        }

        private final int capacity;
        private final LinkedHashMap<String, DNSEntry> cache;
        private long hits = 0;
        private long misses = 0;

        public DNSCache(int capacity) {
            this.capacity = capacity;
            this.cache = new LinkedHashMap<>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, DNSEntry> eldest) {
                    return size() > DNSCache.this.capacity;
                }
            };
        }

        public synchronized String resolve(String domain) {
            cleanupExpired();

            if (cache.containsKey(domain)) {
                DNSEntry entry = cache.get(domain);
                if (!entry.isExpired()) {
                    hits++;
                    return "Cache HIT -> " + entry.ipAddress;
                }
            }

            misses++;
            String upstreamIp = queryUpstreamDNS(domain);
            cache.put(domain, new DNSEntry(domain, upstreamIp, 5)); // small TTL for demo
            return "Cache MISS -> Queried upstream -> " + upstreamIp;
        }

        private String queryUpstreamDNS(String domain) {
            return "172.217.14." + (new Random().nextInt(200) + 1);
        }

        public synchronized void cleanupExpired() {
            Iterator<Map.Entry<String, DNSEntry>> iterator = cache.entrySet().iterator();
            while (iterator.hasNext()) {
                if (iterator.next().getValue().isExpired()) {
                    iterator.remove();
                }
            }
        }

        public synchronized String getCacheStats() {
            long total = hits + misses;
            double hitRate = total == 0 ? 0 : (hits * 100.0 / total);
            return String.format("Hit Rate: %.2f%%, Hits: %d, Misses: %d", hitRate, hits, misses);
        }
    }

    static void demoDNSCache() {
        System.out.println("---- Problem 3: DNS Cache with TTL ----");
        DNSCache dns = new DNSCache(3);
        System.out.println(dns.resolve("google.com"));
        System.out.println(dns.resolve("google.com"));
        System.out.println(dns.getCacheStats());
        System.out.println();
    }

    // =========================================================
    // Problem 4: Plagiarism Detection System
    // =========================================================
    static class PlagiarismDetector {
        private final int n;
        private final Map<String, Set<String>> ngramIndex = new HashMap<>();
        private final Map<String, Set<String>> documentNgrams = new HashMap<>();

        public PlagiarismDetector(int n) {
            this.n = n;
        }

        public void addDocument(String documentId, String content) {
            Set<String> ngrams = extractNGrams(content, n);
            documentNgrams.put(documentId, ngrams);

            for (String gram : ngrams) {
                ngramIndex.computeIfAbsent(gram, k -> new HashSet<>()).add(documentId);
            }
        }

        public void analyzeDocument(String documentId, String content) {
            Set<String> targetNgrams = extractNGrams(content, n);
            Map<String, Integer> matchCounts = new HashMap<>();

            for (String gram : targetNgrams) {
                Set<String> docs = ngramIndex.getOrDefault(gram, Collections.emptySet());
                for (String doc : docs) {
                    matchCounts.put(doc, matchCounts.getOrDefault(doc, 0) + 1);
                }
            }

            System.out.println("Analyzing " + documentId);
            System.out.println("Extracted " + targetNgrams.size() + " n-grams");

            for (Map.Entry<String, Integer> entry : matchCounts.entrySet()) {
                double similarity = (entry.getValue() * 100.0) / targetNgrams.size();
                System.out.printf("Matched with %s -> %d n-grams, Similarity: %.2f%%%n",
                        entry.getKey(), entry.getValue(), similarity);
            }
        }

        private Set<String> extractNGrams(String content, int n) {
            String[] words = content.toLowerCase().replaceAll("[^a-z0-9 ]", "").split("\\s+");
            Set<String> ngrams = new HashSet<>();
            for (int i = 0; i <= words.length - n; i++) {
                StringBuilder sb = new StringBuilder();
                for (int j = 0; j < n; j++) {
                    if (j > 0) sb.append(" ");
                    sb.append(words[i + j]);
                }
                ngrams.add(sb.toString());
            }
            return ngrams;
        }
    }

    static void demoPlagiarismDetector() {
        System.out.println("---- Problem 4: Plagiarism Detection ----");
        PlagiarismDetector detector = new PlagiarismDetector(3);

        detector.addDocument("essay_089.txt", "Java is a programming language used for building applications and systems.");
        detector.addDocument("essay_092.txt", "Data structures like hash maps are very useful in many computer science problems.");

        detector.analyzeDocument("essay_123.txt",
                "Java is a programming language used for building applications. Data structures like hash maps are very useful.");
        System.out.println();
    }

    // =========================================================
    // Problem 5: Real-Time Analytics Dashboard
    // =========================================================
    static class AnalyticsDashboard {
        static class PageViewEvent {
            String url;
            String userId;
            String source;

            PageViewEvent(String url, String userId, String source) {
                this.url = url;
                this.userId = userId;
                this.source = source;
            }
        }

        private final ConcurrentHashMap<String, AtomicInteger> pageViews = new ConcurrentHashMap<>();
        private final ConcurrentHashMap<String, Set<String>> uniqueVisitors = new ConcurrentHashMap<>();
        private final ConcurrentHashMap<String, AtomicInteger> trafficSources = new ConcurrentHashMap<>();

        public void processEvent(PageViewEvent event) {
            pageViews.computeIfAbsent(event.url, k -> new AtomicInteger(0)).incrementAndGet();
            uniqueVisitors.computeIfAbsent(event.url, k -> ConcurrentHashMap.newKeySet()).add(event.userId);
            trafficSources.computeIfAbsent(event.source, k -> new AtomicInteger(0)).incrementAndGet();
        }

        public void getDashboard() {
            System.out.println("Top Pages:");
            pageViews.entrySet().stream()
                    .sorted((a, b) -> Integer.compare(b.getValue().get(), a.getValue().get()))
                    .limit(10)
                    .forEach(entry -> {
                        String url = entry.getKey();
                        int views = entry.getValue().get();
                        int unique = uniqueVisitors.getOrDefault(url, Collections.emptySet()).size();
                        System.out.println(url + " - " + views + " views (" + unique + " unique)");
                    });

            int totalSources = trafficSources.values().stream().mapToInt(AtomicInteger::get).sum();
            System.out.println("Traffic Sources:");
            for (Map.Entry<String, AtomicInteger> entry : trafficSources.entrySet()) {
                double percent = totalSources == 0 ? 0 : (entry.getValue().get() * 100.0 / totalSources);
                System.out.printf("%s: %.2f%%%n", entry.getKey(), percent);
            }
        }
    }

    static void demoAnalyticsDashboard() {
        System.out.println("---- Problem 5: Real-Time Analytics Dashboard ----");
        AnalyticsDashboard dashboard = new AnalyticsDashboard();
        dashboard.processEvent(new AnalyticsDashboard.PageViewEvent("/article/breaking-news", "user_123", "google"));
        dashboard.processEvent(new AnalyticsDashboard.PageViewEvent("/article/breaking-news", "user_456", "facebook"));
        dashboard.processEvent(new AnalyticsDashboard.PageViewEvent("/sports/championship", "user_123", "direct"));
        dashboard.processEvent(new AnalyticsDashboard.PageViewEvent("/article/breaking-news", "user_123", "google"));
        dashboard.getDashboard();
        System.out.println();
    }

    // =========================================================
    // Problem 6: Distributed Rate Limiter (Token Bucket)
    // =========================================================
    static class RateLimiter {
        static class TokenBucket {
            int maxTokens;
            double refillRatePerSecond;
            double tokens;
            long lastRefillTime;

            TokenBucket(int maxTokens, double refillRatePerSecond) {
                this.maxTokens = maxTokens;
                this.refillRatePerSecond = refillRatePerSecond;
                this.tokens = maxTokens;
                this.lastRefillTime = System.currentTimeMillis();
            }

            synchronized boolean allowRequest() {
                refill();
                if (tokens >= 1) {
                    tokens -= 1;
                    return true;
                }
                return false;
            }

            synchronized int getRemainingTokens() {
                refill();
                return (int) tokens;
            }

            private void refill() {
                long now = System.currentTimeMillis();
                double seconds = (now - lastRefillTime) / 1000.0;
                tokens = Math.min(maxTokens, tokens + seconds * refillRatePerSecond);
                lastRefillTime = now;
            }
        }

        private final ConcurrentHashMap<String, TokenBucket> buckets = new ConcurrentHashMap<>();
        private final int maxTokens;
        private final double refillRatePerSecond;

        public RateLimiter(int maxTokens, double refillRatePerSecond) {
            this.maxTokens = maxTokens;
            this.refillRatePerSecond = refillRatePerSecond;
        }

        public String checkRateLimit(String clientId) {
            TokenBucket bucket = buckets.computeIfAbsent(clientId,
                    k -> new TokenBucket(maxTokens, refillRatePerSecond));

            if (bucket.allowRequest()) {
                return "Allowed (" + bucket.getRemainingTokens() + " requests remaining)";
            } else {
                return "Denied (0 requests remaining)";
            }
        }
    }

    static void demoRateLimiter() {
        System.out.println("---- Problem 6: Distributed Rate Limiter ----");
        RateLimiter limiter = new RateLimiter(3, 1.0 / 10.0); // 3 tokens max, slow refill
        System.out.println(limiter.checkRateLimit("abc123"));
        System.out.println(limiter.checkRateLimit("abc123"));
        System.out.println(limiter.checkRateLimit("abc123"));
        System.out.println(limiter.checkRateLimit("abc123"));
        System.out.println();
    }

    // =========================================================
    // Problem 7: Autocomplete System
    // =========================================================
    static class AutocompleteSystem {
        static class TrieNode {
            Map<Character, TrieNode> children = new HashMap<>();
            boolean isWord = false;
        }

        private final TrieNode root = new TrieNode();
        private final Map<String, Integer> frequencyMap = new HashMap<>();

        public void addQuery(String query, int frequency) {
            frequencyMap.put(query, frequencyMap.getOrDefault(query, 0) + frequency);
            TrieNode current = root;
            for (char ch : query.toCharArray()) {
                current = current.children.computeIfAbsent(ch, k -> new TrieNode());
            }
            current.isWord = true;
        }

        public void updateFrequency(String query) {
            addQuery(query, 1);
        }

        public List<String> search(String prefix) {
            TrieNode current = root;
            for (char ch : prefix.toCharArray()) {
                if (!current.children.containsKey(ch)) return Collections.emptyList();
                current = current.children.get(ch);
            }

            List<String> results = new ArrayList<>();
            collectWords(current, new StringBuilder(prefix), results);

            return results.stream()
                    .sorted((a, b) -> Integer.compare(frequencyMap.getOrDefault(b, 0), frequencyMap.getOrDefault(a, 0)))
                    .limit(10)
                    .collect(Collectors.toList());
        }

        private void collectWords(TrieNode node, StringBuilder prefix, List<String> results) {
            if (node.isWord) results.add(prefix.toString());

            for (Map.Entry<Character, TrieNode> entry : node.children.entrySet()) {
                prefix.append(entry.getKey());
                collectWords(entry.getValue(), prefix, results);
                prefix.deleteCharAt(prefix.length() - 1);
            }
        }
    }

    static void demoAutocomplete() {
        System.out.println("---- Problem 7: Autocomplete System ----");
        AutocompleteSystem system = new AutocompleteSystem();
        system.addQuery("java tutorial", 1234567);
        system.addQuery("javascript", 987654);
        system.addQuery("java download", 456789);
        system.updateFrequency("java 21 features");
        system.updateFrequency("java 21 features");

        List<String> suggestions = system.search("jav");
        System.out.println("search(\"jav\") ->");
        for (String s : suggestions) {
            System.out.println(s);
        }
        System.out.println();
    }

    // =========================================================
    // Problem 8: Parking Lot Management with Open Addressing
    // =========================================================
    static class ParkingLotManagement {
        enum Status {EMPTY, OCCUPIED, DELETED}

        static class Spot {
            String licensePlate;
            long entryTime;
            Status status = Status.EMPTY;
        }

        private final Spot[] table;
        private int occupied = 0;
        private int totalProbes = 0;

        public ParkingLotManagement(int size) {
            table = new Spot[size];
            for (int i = 0; i < size; i++) table[i] = new Spot();
        }

        private int hash(String licensePlate) {
            return Math.abs(licensePlate.hashCode()) % table.length;
        }

        public String parkVehicle(String licensePlate) {
            int index = hash(licensePlate);
            int probes = 0;

            while (probes < table.length) {
                int current = (index + probes) % table.length;
                if (table[current].status == Status.EMPTY || table[current].status == Status.DELETED) {
                    table[current].licensePlate = licensePlate;
                    table[current].entryTime = System.currentTimeMillis();
                    table[current].status = Status.OCCUPIED;
                    occupied++;
                    totalProbes += probes;
                    return "Assigned spot #" + current + " (" + probes + " probes)";
                }
                probes++;
            }
            return "Parking lot full";
        }

        public String exitVehicle(String licensePlate) {
            int index = hash(licensePlate);
            int probes = 0;

            while (probes < table.length) {
                int current = (index + probes) % table.length;
                if (table[current].status == Status.EMPTY) break;
                if (table[current].status == Status.OCCUPIED &&
                        licensePlate.equals(table[current].licensePlate)) {

                    long durationMs = System.currentTimeMillis() - table[current].entryTime;
                    double hours = durationMs / 3600000.0;
                    double fee = Math.max(10.0, hours * 5.0);

                    table[current].status = Status.DELETED;
                    occupied--;
                    return String.format("Spot #%d freed, Duration: %.2f hours, Fee: $%.2f", current, hours, fee);
                }
                probes++;
            }
            return "Vehicle not found";
        }

        public String getStatistics() {
            double occupancy = (occupied * 100.0) / table.length;
            double avgProbes = occupied == 0 ? 0 : (totalProbes * 1.0 / occupied);
            return String.format("Occupancy: %.2f%%, Avg Probes: %.2f", occupancy, avgProbes);
        }
    }

    static void demoParkingLot() {
        System.out.println("---- Problem 8: Parking Lot Management ----");
        ParkingLotManagement lot = new ParkingLotManagement(10);
        System.out.println(lot.parkVehicle("ABC-1234"));
        System.out.println(lot.parkVehicle("ABC-1235"));
        System.out.println(lot.parkVehicle("XYZ-9999"));
        System.out.println(lot.exitVehicle("ABC-1234"));
        System.out.println(lot.getStatistics());
        System.out.println();
    }

    // =========================================================
    // Problem 9: Two-Sum Variants for Financial Transactions
    // =========================================================
    static class Transaction {
        int id;
        int amount;
        String merchant;
        String account;
        String time;

        Transaction(int id, int amount, String merchant, String account, String time) {
            this.id = id;
            this.amount = amount;
            this.merchant = merchant;
            this.account = account;
            this.time = time;
        }

        @Override
        public String toString() {
            return "{id:" + id + ", amount:" + amount + ", merchant:" + merchant + ", account:" + account + ", time:" + time + "}";
        }
    }

    static class FinancialTransactionAnalyzer {

        public List<String> findTwoSum(List<Transaction> transactions, int target) {
            Map<Integer, Transaction> map = new HashMap<>();
            List<String> result = new ArrayList<>();

            for (Transaction tx : transactions) {
                int complement = target - tx.amount;
                if (map.containsKey(complement)) {
                    result.add("(" + map.get(complement).id + ", " + tx.id + ")");
                }
                map.put(tx.amount, tx);
            }
            return result;
        }

        public List<String> detectDuplicates(List<Transaction> transactions) {
            Map<String, List<Transaction>> map = new HashMap<>();
            List<String> duplicates = new ArrayList<>();

            for (Transaction tx : transactions) {
                String key = tx.amount + "|" + tx.merchant;
                map.computeIfAbsent(key, k -> new ArrayList<>()).add(tx);
            }


            for (Map.Entry<String, List<Transaction>> entry : map.entrySet()) {
                Set<String> accounts = entry.getValue().stream()
                        .map(t -> t.account)
                        .collect(Collectors.toSet());

                if (accounts.size() > 1 && entry.getValue().size() > 1) {
                    duplicates.add(entry.getValue().toString());
                }
            }
            return duplicates;
        }

        public List<List<Integer>> findKSum(int[] nums, int target, int k) {
            List<List<Integer>> result = new ArrayList<>();
            kSumHelper(nums, target, k, 0, new ArrayList<>(), result);
            return result;
        }

        private void kSumHelper(int[] nums, int target, int k, int start, List<Integer> current, List<List<Integer>> result) {
            if (k == 0 && target == 0) {
                result.add(new ArrayList<>(current));
                return;
            }
            if (k == 0 || start >= nums.length) return;

            for (int i = start; i < nums.length; i++) {
                current.add(nums[i]);
                kSumHelper(nums, target - nums[i], k - 1, i + 1, current, result);
                current.remove(current.size() - 1);
            }
        }
    }

    static void demoFinancialTransactions() {
        System.out.println("---- Problem 9: Financial Transactions ----");
        FinancialTransactionAnalyzer analyzer = new FinancialTransactionAnalyzer();

        List<Transaction> transactions = Arrays.asList(
                new Transaction(1, 500, "Store A", "acc1", "10:00"),
                new Transaction(2, 300, "Store B", "acc2", "10:15"),
                new Transaction(3, 200, "Store C", "acc3", "10:30"),
                new Transaction(4, 500, "Store A", "acc2", "11:00")
        );

        System.out.println("findTwoSum(target=500) -> " + analyzer.findTwoSum(transactions, 500));
        System.out.println("detectDuplicates() -> " + analyzer.detectDuplicates(transactions));
        System.out.println("findKSum(k=3, target=1000) -> " + analyzer.findKSum(new int[]{500, 300, 200}, 1000, 3));
        System.out.println();
    }

    // =========================================================
    // Problem 10: Multi-Level Cache System
    // =========================================================
    static class MultiLevelCache {
        static class VideoData {
            String videoId;
            String content;

            VideoData(String videoId, String content) {
                this.videoId = videoId;
                this.content = content;
            }

            @Override
            public String toString() {
                return "VideoData(" + videoId + ")";
            }
        }

        private final LinkedHashMap<String, VideoData> l1Cache;
        private final LinkedHashMap<String, VideoData> l2Cache;
        private final Map<String, VideoData> l3Database = new HashMap<>();
        private final Map<String, Integer> accessCount = new HashMap<>();

        private int l1Hits = 0, l2Hits = 0, l3Hits = 0;

        public MultiLevelCache(int l1Size, int l2Size) {
            l1Cache = new LinkedHashMap<>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, VideoData> eldest) {
                    return size() > l1Size;
                }
            };

            l2Cache = new LinkedHashMap<>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, VideoData> eldest) {
                    return size() > l2Size;
                }
            };
        }

        public void addToDatabase(String videoId, String content) {
            l3Database.put(videoId, new VideoData(videoId, content));
        }

        public synchronized String getVideo(String videoId) {
            if (l1Cache.containsKey(videoId)) {
                l1Hits++;
                incrementAccess(videoId);
                return "L1 Cache HIT -> " + l1Cache.get(videoId);
            }

            if (l2Cache.containsKey(videoId)) {
                l2Hits++;
                VideoData data = l2Cache.get(videoId);
                l1Cache.put(videoId, data); // promote to L1
                incrementAccess(videoId);
                return "L1 MISS -> L2 HIT -> Promoted to L1 -> " + data;
            }

            if (l3Database.containsKey(videoId)) {
                l3Hits++;
                VideoData data = l3Database.get(videoId);
                l2Cache.put(videoId, data); // put in L2
                incrementAccess(videoId);
                return "L1 MISS -> L2 MISS -> L3 HIT -> Added to L2 -> " + data;
            }

            return "Video not found";
        }

        private void incrementAccess(String videoId) {
            accessCount.put(videoId, accessCount.getOrDefault(videoId, 0) + 1);
        }

        public synchronized String getStatistics() {
            int total = l1Hits + l2Hits + l3Hits;
            if (total == 0) return "No accesses yet";

            return String.format(
                    "L1 Hits: %d, L2 Hits: %d, L3 Hits: %d, Overall Requests: %d",
                    l1Hits, l2Hits, l3Hits, total
            );
        }
    }

    static void demoMultiLevelCache() {
        System.out.println("---- Problem 10: Multi-Level Cache ----");
        MultiLevelCache cache = new MultiLevelCache(2, 3);

        cache.addToDatabase("video_123", "Movie A");
        cache.addToDatabase("video_999", "Movie B");

        System.out.println(cache.getVideo("video_123"));
        System.out.println(cache.getVideo("video_123"));
        System.out.println(cache.getVideo("video_999"));
        System.out.println(cache.getStatistics());
        System.out.println();
    }
}