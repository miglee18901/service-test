package org.example.repository;

import org.aopalliance.intercept.MethodInterceptor;
import org.example.model.ExecutionInfo;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.data.projection.DefaultMethodInvokingMethodInterceptor;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ExecutionInfoRepositoryTest {
    @Test
    void findOne_existingExecution_unwrapsOptional() {
        ExecutionInfo info = new ExecutionInfo();
        ProxyFactory factory = new ProxyFactory();
        factory.setInterfaces(ExecutionInfoRepository.class);
        factory.addAdvice((MethodInterceptor) invocation -> {
            if ("findById".equals(invocation.getMethod().getName())) {
                return Long.valueOf(1L).equals(invocation.getArguments()[0])
                        ? Optional.of(info) : Optional.empty();
            }
            return invocation.proceed();
        });
        factory.addAdvice(new DefaultMethodInvokingMethodInterceptor());
        ExecutionInfoRepository repository = (ExecutionInfoRepository) factory.getProxy();

        assertEquals(info, repository.findOne(1L));
        assertNull(repository.findOne(2L));
    }
}
