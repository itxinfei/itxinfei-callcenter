package com.itxinfei.callcenter.aster.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.web.bind.annotation.RestController;

import java.lang.reflect.Method;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * DEC-17 防回归扫描：aster 任何控制器的出参里不得再出现实体（DO）。
 *
 * <p>背景：DEC-17 曾宣布「控制器裸返 DO 归零」，但禁呼时段 / 拦截记录功能之后又把两处带了回来
 * （见 docs/64 §八十三）。手工复扫会漏，这里把口径变成常驻用例：一旦有人写出
 * {@code R<XxxDO>}、{@code R<Pg<XxxDO>>}、{@code R<List<XxxDO>>}，本用例直接失败并列出方法与签名。</p>
 *
 * <p>已知边界：只认得出现在泛型签名里的 DO；把 DO 塞进 {@code Map}/{@code Object} 返回的写法
 * （如早期 {@code /quiet-period/now}）扫不出来，靠契约用例与评审兜。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
class Dec17ControllerReturnTypeGuardTest {

    private static final String ENTITY_PACKAGE = "com.itxinfei.callcenter.aster.dbs.entity.";

    @Test
    void 控制器出参不得再出现实体DO() {
        Set<String> violations = new TreeSet<>();
        for (Class<?> controller : scanControllers()) {
            for (Method method : controller.getDeclaredMethods()) {
                for (Class<?> raw : rawTypes(method.getGenericReturnType())) {
                    String name = raw.getName();
                    if (name.startsWith(ENTITY_PACKAGE) && name.endsWith("DO")) {
                        violations.add(controller.getSimpleName() + "#" + method.getName()
                                + " 返回 " + method.getGenericReturnType().getTypeName());
                    }
                }
            }
        }
        assertTrue(violations.isEmpty(),
                "以下控制器方法仍在裸返实体 DO，请改 VO 出参：\n" + String.join("\n", violations));
    }

    /**
     * 补盲区：出参名字是 VO、但 VO 本身继承实体的情况。
     *
     * <p>背景：{@code /agent/{id}} 的 {@code AgentDetailVO extends AgentDO} 曾绕过上一条用例——
     * 签名里出现的是 {@code AgentDetailVO}（不是 DO），扫描通过，基类内部字段却整包进了浏览器
     * （见 docs/64 §101）。这里检查出参类型的父类链，一旦撞上本模块实体包立即失败。</p>
     *
     * <p>只看出参：仅作入参的类（如 system 模块的 {@code TenantCreateVO}）不参与判定。
     * 出参 VO 里显式声明的字典翻译容器（如 {@code DialogueAgentListVO.params}）是字段不是父类，不受影响。</p>
     */
    @Test
    void 控制器出参VO不得再继承实体() {
        Set<String> violations = new TreeSet<>();
        for (Class<?> controller : scanControllers()) {
            for (Method method : controller.getDeclaredMethods()) {
                for (Class<?> raw : rawTypes(method.getGenericReturnType())) {
                    for (Class<?> ancestor : ancestors(raw)) {
                        if (ancestor.getName().startsWith(ENTITY_PACKAGE)) {
                            violations.add(controller.getSimpleName() + "#" + method.getName()
                                    + " 出参 " + raw.getName() + " 继承实体 " + ancestor.getName());
                        }
                    }
                }
            }
        }
        assertTrue(violations.isEmpty(),
                "以下控制器方法的出参 VO 仍继承实体，请改纯 POJO 出参：\n" + String.join("\n", violations));
    }

    /** 父类链（不含自身与 Object）。 */
    private static List<Class<?>> ancestors(Class<?> clazz) {
        List<Class<?>> out = new ArrayList<>();
        for (Class<?> c = clazz.getSuperclass(); c != null && c != Object.class; c = c.getSuperclass()) {
            out.add(c);
        }
        return out;
    }

    /**
     * 防空扫：扫描器一旦失效（包名写错、注解过滤失配）会返回 0 个类，主用例就会「零违反」假通过。
     * aster 现有 40+ 个控制器，这里只兜一个宽松下限。
     */
    @Test
    void 扫描确实覆盖到控制器() {
        int scanned = scanControllers().size();
        assertTrue(scanned >= 30, "只扫到 " + scanned + " 个 @RestController，扫描器可能已失效");
    }

    /** 只扫 aster 自己的控制器；用 @RestController 过滤，避免把 Feign 接口与普通类算进来。 */
    private Set<Class<?>> scanControllers() {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));
        Set<Class<?>> classes = new HashSet<>();
        for (BeanDefinition definition : scanner.findCandidateComponents("com.itxinfei.callcenter.aster.controller")) {
            try {
                classes.add(Class.forName(definition.getBeanClassName()));
            } catch (ClassNotFoundException ignored) {
                // 扫描期类加载不到的直接跳过，不影响主流程
            }
        }
        return classes;
    }

    /** 递归拆开参数化类型（R&lt;Pg&lt;XxxDO&gt;&gt; → R、Pg、XxxDO），把最内层实体类找出来。 */
    private static List<Class<?>> rawTypes(Type type) {
        List<Class<?>> out = new ArrayList<>();
        collect(type, out);
        return out;
    }

    private static void collect(Type type, List<Class<?>> out) {
        if (type instanceof ParameterizedType parameterized) {
            collect(parameterized.getRawType(), out);
            for (Type argument : parameterized.getActualTypeArguments()) {
                collect(argument, out);
            }
        } else if (type instanceof Class<?> clazz) {
            out.add(clazz);
        }
    }
}
