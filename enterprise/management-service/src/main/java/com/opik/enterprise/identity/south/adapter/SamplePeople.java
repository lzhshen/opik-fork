package com.opik.enterprise.identity.south.adapter;

import com.opik.enterprise.identity.south.port.EmployeeProfile;
import java.util.List;
import java.util.Optional;

/** The sample people of enterprise/prd/reference/fixtures.md, shared by the stub adapters. */
final class SamplePeople {

    static final List<EmployeeProfile> ALL = List.of(
            new EmployeeProfile("zhang.wei", "张伟", "AI 平台部"),
            new EmployeeProfile("li.na", "李娜", "研发 · Agent 组"),
            new EmployeeProfile("wang.lei", "王磊", "研发 · Agent 组"),
            new EmployeeProfile("liu.yang", "刘洋", "产品部"),
            new EmployeeProfile("zhou.ting", "周婷", "客服部"),
            new EmployeeProfile("chen.jing", "陈静", "客服部"),
            new EmployeeProfile("sun.hao", "孙浩", "风控部"),
            new EmployeeProfile("lin.yue", "林悦", "风控部"),
            new EmployeeProfile("zhao.min", "赵敏", "研发 · 搜索组"),
            new EmployeeProfile("wu.qiang", "吴强", "研发 · 搜索组"),
            new EmployeeProfile("xu.li", "徐丽", "数据科学部"),
            new EmployeeProfile("he.fang", "何芳", "测试部"),
            new EmployeeProfile("gao.peng", "高鹏", "研发 · Agent 组"),
            new EmployeeProfile("ma.chao", "马超", "运营部"));

    private SamplePeople() {
    }

    static Optional<EmployeeProfile> find(String account) {
        return ALL.stream().filter(person -> person.account().equals(account)).findFirst();
    }
}
