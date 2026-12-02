package vn.edu.stu.portal.web;

import vn.edu.stu.portal.config.DataSourceProvider;
import vn.edu.stu.portal.config.TimeUtil;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Public health-check endpoint verifying API & SQL Server connectivity.
 */
@WebServlet(name = "HealthServlet", urlPatterns = {"/api/v1/health"})
public class HealthServlet extends BaseApiServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        boolean dbUp = DataSourceProvider.isHealthy();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("status", dbUp ? "UP" : "DEGRADED");
        data.put("service", "STU Academic Training Portal - Java Core API");
        data.put("database", dbUp ? "CONNECTED" : "UNAVAILABLE");
        data.put("timezone", TimeUtil.ZONE_VN.getId());
        data.put("serverTime", TimeUtil.nowIso());
        writeSuccess(resp, dbUp ? HttpServletResponse.SC_OK : HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                data, dbUp ? "Hệ thống Java Core API đang hoạt động ổn định." : "Không thể kết nối SQL Server.");
    }
}
