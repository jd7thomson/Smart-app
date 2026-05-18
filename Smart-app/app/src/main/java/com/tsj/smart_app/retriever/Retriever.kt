package com.tsj.smart_app.retriever

interface Retriever {
    suspend fun answer(query: String): Answer
}

class RetrieverException(msg: String, cause: Throwable? = null) : RuntimeException(msg, cause)
