package com.figuras.persistencia;

import org.springframework.data.mongodb.repository.MongoRepository;

public interface FiguraRepository extends MongoRepository<FiguraDocumento, String> {
}

