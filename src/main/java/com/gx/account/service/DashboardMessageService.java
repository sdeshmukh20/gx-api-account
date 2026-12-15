package com.gx.account.service;

import com.gx.account.model.DashboardMessage;
import org.springframework.stereotype.Service;

@Service
public class DashboardMessageService {
    public static final String PUBLIC_MESSAGE = "Hello, this is GX Bank";

    public DashboardMessage getDashboardMessage() {
        return new DashboardMessage(PUBLIC_MESSAGE);
    }
}
