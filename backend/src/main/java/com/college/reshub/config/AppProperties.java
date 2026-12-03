package com.college.reshub.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@Data
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private Storage storage = new Storage();
    private Jwt jwt = new Jwt();
    private Recommend recommend = new Recommend();
    private Similarity similarity = new Similarity();
    private Seed seed = new Seed();
    private Cors cors = new Cors();
    private Cache cache = new Cache();

    @Data
    public static class Storage {
        private String root = "./data/uploads";
        private List<String> allowedExtensions = new ArrayList<>();
    }

    @Data
    public static class Cors {
        /** 逗号分隔的允许来源；开发默认全开，生产必须收敛 */
        private String allowedOrigins = "*";
    }

    @Data
    public static class Cache {
        private long hotSeconds = 60;
        private long recommendSeconds = 30;
    }

    @Data
    public static class Jwt {
        private String secret;
        private long expireMinutes = 720;
    }

    @Data
    public static class Recommend {
        private String baseUrl = "http://127.0.0.1:8000";
        private int connectTimeoutMs = 300;
        private int readTimeoutMs = 800;
        private int topN = 12;
        private int hotSize = 12;
    }

    @Data
    public static class Similarity {
        private double threshold = 0.6;
        private int candidateLimit = 500;
    }

    @Data
    public static class Seed {
        private boolean enabled = true;
        private String password = "123456";
    }
}
