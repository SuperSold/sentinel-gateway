package com.mubashir.springbootlearning.service;
import com.mubashir.springbootlearning.dto.HelloResponse;
import org.springframework.stereotype.Service;

@Service
public class HelloService {

    public HelloResponse getMessage() {
        return new HelloResponse(
                "Hello Sentinel Gateway!",
                "SUCCESS"
        );
    }

}
