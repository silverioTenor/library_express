package org.libraryexpress.infrastructure.api.routes;

import static org.libraryexpress.infrastructure.api.enums.HttpVerb.*;

import org.libraryexpress.domain.user.enums.Permission;
import org.libraryexpress.infrastructure.api.controller.LoanController;
import org.libraryexpress.infrastructure.api.guard.AuthenticationGuard;
import org.libraryexpress.infrastructure.api.guard.PermissionGuard;
import org.libraryexpress.infrastructure.api.routing.Router;

public class LoanRouteModule implements HttpRouteModule {

    private final LoanController controller;
    private final AuthenticationGuard authenticationGuard;

    public LoanRouteModule(LoanController controller, AuthenticationGuard authenticationGuard) {
        this.controller = controller;
        this.authenticationGuard = authenticationGuard;
    }

    @Override
    public void register(Router router) {
        PermissionGuard permissionGuard = new PermissionGuard(Permission.LOAN_MANAGE);
        router.register(POST, "/loans", controller::create, authenticationGuard, permissionGuard);
        router.register(GET, "/loans", controller::search, authenticationGuard, permissionGuard);
        router.register(POST, "/loans/{loanId}/returns", controller::loanReturn, authenticationGuard, permissionGuard);
        router.register(
                PATCH,
                "/loans/{loanId}/close-overdue",
                controller::closeOverdueLoan,
                authenticationGuard,
                permissionGuard);
    }
}
