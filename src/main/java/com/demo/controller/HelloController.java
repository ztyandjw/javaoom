package com.demo.controller;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;

@RestController
public class HelloController {

    private static final Logger log = LoggerFactory.getLogger(HelloController.class);
    private static final List<byte[]> memoryHog = new ArrayList<>();
    private final Counter helloCounter;
    private final Counter oomCounter;

    public HelloController(MeterRegistry registry) {
        this.helloCounter = Counter.builder("hello.requests.total")
                .description("Total hello requests")
                .register(registry);
        this.oomCounter = Counter.builder("oom.triggers.total")
                .description("Total OOM triggers")
                .register(registry);
    }

    @GetMapping("/hello")
    public String hello() {
        helloCounter.increment();
        return "Hello, World!";
    }

    @GetMapping("/oom")
    public String oom() {
        oomCounter.increment();
        int sizeMb = 150;
        memoryHog.add(new byte[sizeMb * 1024 * 1024]);
        log.info("Allocated {}MB, memoryHog total: {} MB", sizeMb, memoryHog.size() * sizeMb);
        return "Allocated " + sizeMb + "MB, total held: " + (memoryHog.size() * sizeMb) + " MB";
    }
}
