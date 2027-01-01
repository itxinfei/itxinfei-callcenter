package com.itxinfei.callcenter.boot.config;

import com.itxinfei.callcenter.platform.dbs.support.Wrappers;
import com.itxinfei.callcenter.system.dbs.dao.role.CoreFunctionDao;
import com.itxinfei.callcenter.system.dbs.entity.function.CoreFunction;
import com.mybatisflex.core.query.QueryWrapper;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 页面权限功能码自检：启动后确认 tb_core_function 里有页面级叶子（{@code ITXINFEI_CALLCENTER_PAGE_*}）。
 * <p>
 * 前端 {@code src/consts/menu.ts} 的每个菜单叶都挂了 {@code perm}，{@code BasicLayout} 只有在后端
 * {@code /core/function/listMenuTree} 返回对应编码时才显示该菜单——接口就绪前放行、就绪后严格匹配。
 * 一旦库里没有这些码，侧栏会静默地几乎全空（只剩系统配置等旧编码页面），页面本身却仍能被直接 URL 打开，
 * 现场很难一眼看出是「初始化脚本没跑」。2026-12-07 的 {@code 6ba71a37} 就踩过这个坑：SQL 只落在本地 sql/，
 * 从未执行，admin 登录后 11 个分组只剩 3 个。这里把它变成一条明确的启动告警。
 * <p>
 * 只打日志、不阻断启动：库连不上或表还没建时按「自检失败」处理，不影响正常引导。
 *
 * @author itxinfei（心飞为你飞）
 */
@Component
@RequiredArgsConstructor
public class PagePermissionSelfCheck {

    private static final Logger log = LoggerFactory.getLogger(PagePermissionSelfCheck.class);

    /** 页面级功能码前缀：前端 menu.ts 的 perm 与后台「菜单权限」页共用这套编码 */
    private static final String PAGE_CODE_PREFIX = "ITXINFEI_CALLCENTER_PAGE_";

    /** 关键页面：缺任一都会让整片业务域消失，逐个点名查而不是只看总数 */
    private static final List<String> REQUIRED_PAGES = List.of(
            "ITXINFEI_CALLCENTER_PAGE_DASHBOARD",
            "ITXINFEI_CALLCENTER_PAGE_SEAT",
            "ITXINFEI_CALLCENTER_PAGE_IVR_FLOW",
            "ITXINFEI_CALLCENTER_PAGE_LINE_PROVIDER",
            "ITXINFEI_CALLCENTER_PAGE_EVAL");

    private final CoreFunctionDao functionDao;

    @EventListener(ApplicationReadyEvent.class)
    public void check() {
        try {
            long total = countPages();
            if (total == 0) {
                log.warn("[itxinfei-callcenter] 页面权限功能码缺失：tb_core_function 里没有任何 {}* 记录，"
                                + "管理端侧栏会几乎全空（只剩旧编码的系统页）。"
                                + "请执行 sql/itxinfei-callcenter-db-menu-pages-*.sql 初始化，步骤见 README「建库」一节。",
                        PAGE_CODE_PREFIX);
                return;
            }
            List<String> missing = REQUIRED_PAGES.stream().filter(code -> !exists(code)).toList();
            if (!missing.isEmpty()) {
                log.warn("[itxinfei-callcenter] 页面权限功能码不全：当前 {} 条 {}*，缺 {}；"
                                + "缺码对应的页面菜单会被隐藏，请确认已按最新版本执行 sql/itxinfei-callcenter-db-menu-pages-*.sql。",
                        total, PAGE_CODE_PREFIX, missing);
            } else {
                log.info("[itxinfei-callcenter] 页面权限功能码自检通过：{} 条 {}*，关键页面齐全。", total, PAGE_CODE_PREFIX);
            }
        } catch (Exception e) {
            // 自检失败可能是库未就绪、表不存在（首次启动建库前）——只提示，不影响启动
            log.warn("[itxinfei-callcenter] 页面权限功能码自检未完成（不影响启动）：{}", e.getMessage());
        }
    }

    private long countPages() {
        QueryWrapper wrapper = Wrappers.getQueryWrapper().like(CoreFunction::getCode, PAGE_CODE_PREFIX);
        Long value = functionDao.getMapper().selectCountByQuery(wrapper);
        return value == null ? 0L : value;
    }

    private boolean exists(String code) {
        QueryWrapper wrapper = Wrappers.getQueryWrapper().eq(CoreFunction::getCode, code);
        Long value = functionDao.getMapper().selectCountByQuery(wrapper);
        return value != null && value > 0;
    }

}
