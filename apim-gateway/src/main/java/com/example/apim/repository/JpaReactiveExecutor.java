package com.example.apim.repository;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.List;
import java.util.concurrent.Callable;

final class JpaReactiveExecutor {

    private JpaReactiveExecutor() {
    }

    static <T> Mono<T> mono(Callable<T> operation) {
        return Mono.fromCallable(operation).subscribeOn(Schedulers.boundedElastic());
    }

    static <T> Flux<T> flux(Callable<List<T>> operation) {
        return mono(operation).flatMapMany(Flux::fromIterable);
    }
}
