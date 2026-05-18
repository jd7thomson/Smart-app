package com.tsj.smart_app.compiler

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class CompilerModule {
    @Binds abstract fun bindCompiler(impl: CompilerImpl): Compiler
}
