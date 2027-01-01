package com.itxinfei.callcenter.system.controller;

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
 * DEC-17 防回归扫描（upms/system）：本模块任何控制器的出参里不得再出现实体类。
 *
 * <p>背景：DEC-17 在 upms / ops 曾是主要战场，改造后已清零，但当时没有常驻用例兜底；
 * aster 已有同款守卫（docs/64 §八十四）。这里把同一口径复制到 system 模块，
 * 一旦有人写出 {@code R<Xxx>}、{@code R<Pg<Xxx>>}、{@code R<List<Xxx>>}（Xxx 为实体），
 * 本用例直接失败并列出方法与签名。</p>
 *
 * <p>本模块原有 10 处裸返实体已于 2026-12-31 收口（docs/64 §九十），本类常驻兜底、不再禁用。</p>
 *
 * <p>判定口径：类的全限定名包含 {@code .dbs.entity.} 即视为实体（本仓实体统一放该包下，
 * 且并非都以 DO 结尾，如 CoreUser / LogOperate）。已知边界：只认得出现在泛型签名里的实体，
 * 塞进 {@code Map}/{@code Object} 返回的写法扫不出来，靠契约用例与评审兜。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
class Dec17ControllerReturnTypeGuardTest {

    /** 实体包标记：本仓各模块实体统一放在 {@code com.itxinfei.callcenter.<module>.dbs.entity} 下 */
    private static final String ENTITY_MARKER = ".dbs.entity.";

    private static final String CONTROLLER_PACKAGE = "com.itxinfei.callcenter.system.controller";

    @Test
    void 控制器出参不得再出现实体() {
        Set<String> violations = new TreeSet<>();
        for (Class<?> controller : scanControllers()) {
            for (Method method : controller.getDeclaredMethods()) {
                for (Class<?> raw : rawTypes(method.getGenericReturnType())) {
                    if (raw.getName().contains(ENTITY_MARKER)) {
                        violations.add(controller.getSimpleName() + "#" + method.getName()
                                + " 返回 " + method.getGenericReturnType().getTypeName());
                    }
                }
            }
        }
        assertTrue(violations.isEmpty(),
                "以下控制器方法仍在裸返实体，请改 VO 出参：\n" + String.join("\n", violations));
    }

    /**
     * 补盲区：出参名字是 VO、但 VO 本身继承实体的情况。
     *
     * <p>背景：{@code /core/dict/listByType}（{@code DictVO extends CoreDict}）、
     * {@code /core/function/listByParent}（{@code FunctionVO extends CoreFunction}）与
     * {@code /core/city/get}（{@code CityVO extends CoreCity}）都绕过上一条用例——签名里是 VO，
     * 基类内部字段却整包进了浏览器（见 docs/64 §101）。这里检查出参类型的父类链。</p>
     *
     * <p>只看出参：仅作入参的类（如 {@code TenantCreateVO}）不参与判定；
     * 出参 VO 显式声明的字典翻译容器（如 {@code DictVO.params}）是字段不是父类，不受影响。</p>
     */
    @Test
    void 控制器出参VO不得再继承实体() {
        Set<String> violations = new TreeSet<>();
        for (Class<?> controller : scanControllers()) {
            for (Method method : controller.getDeclaredMethods()) {
                for (Class<?> raw : rawTypes(method.getGenericReturnType())) {
                    for (Class<?> ancestor : ancestors(raw)) {
                        if (ancestor.getName().contains(ENTITY_MARKER)) {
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
     * system 模块现有 12 个控制器，这里兜一个宽松下限。
     */
    @Test
    void 扫描确实覆盖到控制器() {
        int scanned = scanControllers().size();
        assertTrue(scanned >= 3, "只扫到 " + scanned + " 个 @RestController，扫描器可能已失效");
    }

    /** 只扫本模块自己的控制器；用 @RestController 过滤，避免把 Feign 接口与普通类算进来。 */
    private Set<Class<?>> scanControllers() {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));
        Set<Class<?>> classes = new HashSet<>();
        for (BeanDefinition definition : scanner.findCandidateComponents(CONTROLLER_PACKAGE)) {
            try {
                classes.add(Class.forName(definition.getBeanClassName()));
            } catch (ClassNotFoundException ignored) {
                // 扫描期类加载不到的直接跳过，不影响主流程
            }
        }
        return classes;
    }

    /** 递归拆开参数化类型（R&lt;Pg&lt;Xxx&gt;&gt; → R、Pg、Xxx），把最内层实体类找出来。 */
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
