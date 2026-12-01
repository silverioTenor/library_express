package org.libraryexpress.infrastructure.api.routes;

import static org.libraryexpress.infrastructure.api.enums.HttpVerb.*;

import org.libraryexpress.domain.user.enums.Permission;
import org.libraryexpress.infrastructure.api.controller.CustomerController;
import org.libraryexpress.infrastructure.api.guard.AuthenticationGuard;
import org.libraryexpress.infrastructure.api.guard.PermissionGuard;
import org.libraryexpress.infrastructure.api.routing.Router;

public class CustomerRouteModule implements HttpRouteModule {

    private final CustomerController controller;
    private final AuthenticationGuard authenticationGuard;

    public CustomerRouteModule(CustomerController controller, AuthenticationGuard authenticationGuard) {
        this.controller = controller;
        this.authenticationGuard = authenticationGuard;
    }

    @Override
    public void register(Router router) {
        PermissionGuard permissionGuard = new PermissionGuard(Permission.CUSTOMER_MANAGE);
        router.register(POST, "/customers", controller::create, authenticationGuard, permissionGuard);
        router.register(
                PATCH, "/customers/{id}/update-email", controller::updateEmail, authenticationGuard, permissionGuard);
        router.register(GET, "/customers", controller::search, authenticationGuard, permissionGuard);
    }
}
