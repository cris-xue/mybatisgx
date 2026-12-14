package com.mybatisgx.dsl.mgxsql;

import com.mybatisgx.exception.MybatisgxException;
import org.junit.Assert;
import org.junit.Before;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runners.MethodSorters;

/**
 * MgxsqlScanner 测试（v5 语法）
 *
 * @author 薛承城
 * @date 2026/7/8
 */
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class MgxsqlScannerTest {

    private MgxsqlScanner scanner;

    @Before
    public void setUp() {
        this.scanner = new MgxsqlScanner();
    }

    // ==================== where 转 <where> ====================

    @Test
    public void test01_whereToWhereTag() {
        String input = "select * from t_user where id = :id";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <where> 标签", output.contains("<where>"));
        Assert.assertTrue("应包含 </where> 标签", output.contains("</where>"));
        Assert.assertTrue("应保留 id = #{id}", output.contains("id = #{id}"));
    }

    // ==================== set 转 <set> ====================

    @Test
    public void test02_setToSetTag() {
        String input = "update t_user set name = :name where id = :id";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <set> 标签", output.contains("<set>"));
        Assert.assertTrue("应包含 </set> 标签", output.contains("</set>"));
        Assert.assertTrue("应包含 <where> 标签", output.contains("<where>"));
    }

    // ==================== #[body] 无 guard 条件体 ====================

    @Test
    public void test03_noGuardCondition() {
        String input = "select * from t_user where #[name = :name]";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <if> 标签", output.contains("<if"));
        Assert.assertTrue("应包含 isNotEmpty(name)", output.contains("isNotEmpty(name)"));
        Assert.assertTrue("应包含 name = #{name}", output.contains("name = #{name}"));
        Assert.assertTrue("应包含 </if>", output.contains("</if>"));
    }

    @Test
    public void test04_noGuardWithFixedCondition() {
        String input = "select * from t_user where #[name = :name] and age = :age";
        String output = this.scanner.process(input);
        Assert.assertTrue("#[name] 应在 <if> 内", output.contains("<if"));
        Assert.assertTrue("age = #{age} 不应在 <if> 内", output.contains("age = #{age}"));
    }

    @Test
    public void test05_noGuardWithAndPrefix() {
        String input = "select * from t_user where id = :id #[and status = :status]";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <if>", output.contains("<if"));
        Assert.assertTrue("应包含 isNotEmpty(status)", output.contains("isNotEmpty(status)"));
        Assert.assertTrue("and 应在条件体内", output.contains("and status = #{status}"));
    }

    @Test
    public void test06_noGuardWithOrPrefix() {
        String input = "select * from t_user where id = :id #[or name = :name]";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <if>", output.contains("<if"));
        Assert.assertTrue("or 应在条件体内", output.contains("or name = #{name}"));
    }

    @Test
    public void test07_noGuardMultilineBody() {
        String input = "select * from t_user where #[\n    or (name like :name\n        and age = :age)\n]";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <if>", output.contains("<if"));
        Assert.assertTrue("应包含 isNotEmpty(name)", output.contains("isNotEmpty(name)"));
        Assert.assertTrue("应包含 isNotEmpty(age)", output.contains("isNotEmpty(age)"));
        Assert.assertTrue("应包含 #{name}", output.contains("#{name}"));
        Assert.assertTrue("应包含 #{age}", output.contains("#{age}"));
    }

    @Test
    public void test08_noGuardLikePattern() {
        String input = "select * from t_user where #[name like %:name%]";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <if>", output.contains("<if"));
        Assert.assertTrue("应包含 isNotEmpty(name)", output.contains("isNotEmpty(name)"));
        Assert.assertTrue("应包含 <bind", output.contains("<bind"));
        Assert.assertTrue("应包含 _like_name", output.contains("_like_name"));
    }

    @Test
    public void test09_noGuardInClause() {
        String input = "select * from t_user where #[id in :idList]";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <if>", output.contains("<if"));
        Assert.assertTrue("应包含 isNotEmpty(idList)", output.contains("isNotEmpty(idList)"));
        Assert.assertTrue("应包含 <foreach", output.contains("<foreach"));
        Assert.assertTrue("collection 应为 idList", output.contains("collection=\"idList\""));
    }

    // ==================== #if(expr)[body] 有 guard 条件体 ====================

    @Test
    public void test10_explicitGuard() {
        String input = "select * from t_user where id = :id #if(:age > 2 && :age < 18)[or(name like :name and age = :age)]";
        String output = this.scanner.process(input);
        Assert.assertTrue("表达式应写入 test（去冒号并转义）", output.contains("age &gt; 2 and age &lt; 18"));
        Assert.assertTrue("条件体中 :name 应转为 #{name}", output.contains("#{name}"));
        Assert.assertTrue("条件体中 :age 应转为 #{age}", output.contains("#{age}"));
        Assert.assertTrue("or 应在条件体内", output.contains("or("));
    }

    @Test
    public void test11_emptyGuardRejected() {
        // 空 guard（#if()）不再沉默退化为自动 guard，parse 阶段硬错（mgxsql-if-when-empty-guard-reject）
        String input = "select * from t_user where #if()[and status = :status]";
        try {
            this.scanner.process(input);
            Assert.fail("应抛 MybatisgxException: " + input);
        } catch (MybatisgxException e) {
            Assert.assertTrue("消息应含[圆括号内表达式不能为空]，实际: " + e.getMessage(),
                    e.getMessage().contains("圆括号内表达式不能为空"));
        }
    }

    @Test
    public void test12_guardWithoutColon() {
        String input = "select * from t_user where #if(age > 2)[name = :name]";
        String output = this.scanner.process(input);
        Assert.assertTrue("test 应为 age &gt; 2（转义）", output.contains("age &gt; 2"));
        Assert.assertTrue("条件体中 :name 应转为 #{name}", output.contains("#{name}"));
    }

    @Test
    public void test13_guardColonStrip() {
        String input = "select * from t_user where #if(:age > 2)[age = :age]";
        String output = this.scanner.process(input);
        Assert.assertTrue("guard 应为 age &gt; 2（去冒号并转义）", output.contains("age &gt; 2"));
        Assert.assertTrue("body 应为 age = #{age}", output.contains("age = #{age}"));
    }

    @Test
    public void test14_guardMixedColon() {
        String input = "select * from t_user where #if(:age > minAge && maxAge > :age)[age = :age]";
        String output = this.scanner.process(input);
        Assert.assertTrue("guard 应去冒号并转义，保留裸标识符", output.contains("age &gt; minAge and maxAge &gt; age"));
        Assert.assertTrue("body 应为 age = #{age}", output.contains("age = #{age}"));
    }

    // ==================== 语法错误检测 ====================

    @Test(expected = MybatisgxException.class)
    public void test15_hashParenWithoutBracket() {
        // #if() 后跟 {} 是 v3 语法，v4 不再支持
        String input = "select * from t_user where #if(){name = :name}";
        this.scanner.process(input);
    }

    @Test(expected = MybatisgxException.class)
    public void test16_hashBracketNotClosed() {
        String input = "select * from t_user where #[name = :name";
        this.scanner.process(input);
    }

    @Test(expected = MybatisgxException.class)
    public void test17_hashWithNumber() {
        String input = "select * from t_user where\n  #123";
        this.scanner.process(input);
    }

    // ==================== 嵌套条件体 ====================

    @Test
    public void test18_nestedGuardBlocks() {
        String input = "select * from t_user where #if(:type = 1)[#[and category = :category] #if(:subType = 2)[#[and tag = :tag]]]";
        String output = this.scanner.process(input);
        int ifCount = this.countOccurrences(output, "<if");
        Assert.assertTrue("应有至少 3 个 <if> 标签", ifCount >= 3);
        Assert.assertTrue("外层 guard 应包含 type = 1", output.contains("type = 1"));
        Assert.assertTrue("应包含 isNotEmpty(category)", output.contains("isNotEmpty(category)"));
        Assert.assertTrue("应包含 subType = 2", output.contains("subType = 2"));
        Assert.assertTrue("应包含 isNotEmpty(tag)", output.contains("isNotEmpty(tag)"));
    }

    // ==================== 形式1：#condition 单条件简写（独占一行） ====================

    @Test
    public void test19_form1Basic() {
        String input = "select * from t_user where\n  #id = :id";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <if>", output.contains("<if"));
        Assert.assertTrue("应包含 isNotEmpty(id)", output.contains("isNotEmpty(id)"));
        Assert.assertTrue("应包含 id = #{id}", output.contains("id = #{id}"));
        Assert.assertTrue("应包含 </if>", output.contains("</if>"));
    }

    @Test
    public void test20_form1LikePattern() {
        String input = "select * from t_user where\n  #name like %:name%";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <if>", output.contains("<if"));
        Assert.assertTrue("应包含 isNotEmpty(name)", output.contains("isNotEmpty(name)"));
        Assert.assertTrue("应包含 <bind", output.contains("<bind"));
    }

    @Test
    public void test21_form1InClause() {
        String input = "select * from t_user where\n  #id in :idList";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <if>", output.contains("<if"));
        Assert.assertTrue("应包含 isNotEmpty(idList)", output.contains("isNotEmpty(idList)"));
        Assert.assertTrue("应包含 <foreach", output.contains("<foreach"));
    }

    @Test(expected = MybatisgxException.class)
    public void test22_form1InlineAndReportsError() {
        // v5: 形式1行内 and/or 报语法错误
        String input = "select * from t_user where\n  #id = :id and name = :name";
        this.scanner.process(input);
    }

    // ==================== in :list 转 <foreach> ====================

    @Test
    public void test23_simpleInToForeach() {
        String input = "select * from t_user where id in :idList";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <foreach", output.contains("<foreach"));
        Assert.assertTrue("collection 应为 idList", output.contains("collection=\"idList\""));
        Assert.assertTrue("应包含 #{item}", output.contains("#{item}"));
    }

    @Test
    public void test24_implicitInCondition() {
        String input = "select * from t_user where #[id in :idList]";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <if>", output.contains("<if"));
        Assert.assertTrue("应包含 <foreach", output.contains("<foreach"));
        Assert.assertTrue("test 应包含 isNotEmpty(idList)", output.contains("isNotEmpty(idList)"));
    }

    // ==================== 复杂类型 IN ====================

    @Test
    public void test25_complexInToForeach() {
        String input = "select * from t_user where id in (item:idList)=>$item.id";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <foreach", output.contains("<foreach"));
        Assert.assertTrue("item 应为自定义名", output.contains("item=\"item\""));
        Assert.assertTrue("应包含 #{item.id}", output.contains("#{item.id}"));
    }

    @Test
    public void test26_explicitComplexIn() {
        String input = "select * from t_user where #if(idList != null)[id in (item:idList)=>$item.id]";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <if test=\"idList != null\">", output.contains("idList != null"));
        Assert.assertTrue("应包含 <foreach", output.contains("<foreach"));
        Assert.assertTrue("应包含 #{item.id}", output.contains("#{item.id}"));
    }

    // ==================== LIKE 模式 ====================

    @Test
    public void test27_likeBothSides() {
        String input = "select * from t_user where #[name like %:name%]";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <bind", output.contains("<bind"));
        Assert.assertTrue("应包含 _like_name", output.contains("_like_name"));
        Assert.assertTrue("value 应包含 '%' + name + '%'", output.contains("'%' + name + '%'"));
    }

    @Test
    public void test28_likeRightSide() {
        String input = "select * from t_user where #[name like :name%]";
        String output = this.scanner.process(input);
        Assert.assertTrue("value 应包含 name + '%'", output.contains("name + '%'"));
    }

    @Test
    public void test29_likeLeftSide() {
        String input = "select * from t_user where #[name like %:name]";
        String output = this.scanner.process(input);
        Assert.assertTrue("value 应包含 '%' + name", output.contains("'%' + name"));
    }

    // ==================== :param → #{param} 参数绑定 ====================

    @Test
    public void test30_paramRefConversion() {
        String input = "select * from t_user where id = :id";
        String output = this.scanner.process(input);
        Assert.assertTrue(":id 应转为 #{id}", output.contains("#{id}"));
    }

    @Test
    public void test31_nestedParamRef() {
        String input = "select * from t_user where user.name = :user.name";
        String output = this.scanner.process(input);
        Assert.assertTrue(":user.name 应转为 #{user.name}", output.contains("#{user.name}"));
    }

    @Test
    public void test32_backwardCompatParamRef() {
        String input = "select * from t_user where id = #{id}";
        String output = this.scanner.process(input);
        Assert.assertTrue("#{id} 应原样保留", output.contains("#{id}"));
    }

    @Test
    public void test33_mixedParamRefs() {
        String input = "select * from t_user where id = :id and name = #{name}";
        String output = this.scanner.process(input);
        Assert.assertTrue(":id 应转为 #{id}", output.contains("id = #{id}"));
        Assert.assertTrue("#{name} 应原样保留", output.contains("name = #{name}"));
    }

    // ==================== XML 标签透传 ====================

    @Test
    public void test34_xmlTagPassthrough() {
        String input = "select * from t_user where id in :idList and <if test=\"id != null\">id = #{id}</if>";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <foreach", output.contains("<foreach"));
        Assert.assertTrue("XML if 标签应原样保留", output.contains("<if test=\"id != null\">id = #{id}</if>"));
    }

    // ==================== 字符串字面量跳过 ====================

    @Test
    public void test35_stringLiteralSkip() {
        String input = "select * from t_user where name = 'where something' and #[code = :code]";
        String output = this.scanner.process(input);
        Assert.assertTrue("字符串内的 where 不触发 <where>", output.contains("'where something'"));
        Assert.assertTrue("#[code] 应生成 <if>", output.contains("<if"));
    }

    // ==================== UPDATE SET ====================

    @Test
    public void test36_updateSet() {
        String input = "update t_user set #[name = :name], #[age = :age] where id = :id";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <set>", output.contains("<set>"));
        Assert.assertTrue("应包含 </set>", output.contains("</set>"));
        Assert.assertTrue("应包含 <where>", output.contains("<where>"));
        Assert.assertTrue("name 应在 <if> 内", output.contains("name = #{name}"));
        Assert.assertTrue("age 应在 <if> 内", output.contains("age = #{age}"));
    }

    @Test
    public void test37_updateSetWithGuard() {
        String input = "update t_user set #if(name != null)[name = :name] where id = :id";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <set>", output.contains("<set>"));
        Assert.assertTrue("guard 应为 name != null", output.contains("name != null"));
        Assert.assertTrue("body 应为 name = #{name}", output.contains("name = #{name}"));
    }

    // ==================== DELETE ====================

    @Test
    public void test38_delete() {
        String input = "delete from t_user where #[name = :name] or id in :idList";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <where>", output.contains("<where>"));
        Assert.assertTrue("#[name] 应在 <if> 内", output.contains("<if"));
        Assert.assertTrue("in 应转 <foreach>", output.contains("<foreach"));
    }

    // ==================== # 后非法字符报语法错误 ====================

    @Test
    public void test39_hashInNormalDomainPassthrough() {
        String input = "select # from t_user where id = :id";
        String output = this.scanner.process(input);
        Assert.assertTrue("NORMAL 域 # 应原样输出", output.contains("#"));
    }

    // ==================== #{param} 原样透传与 # 条件节点共存（范围块） ====================

    @Test
    public void test40_hashParamRefWithCondition() {
        // 条件范围块内 #{param} 原样保留，#condition 必须独占一行
        String input = "select * from t_user where id = #{id}\n  #[name = :name]";
        String output = this.scanner.process(input);
        Assert.assertTrue("#{id} 应原样输出", output.contains("#{id}"));
        Assert.assertTrue("#[name] 应解析为条件节点", output.contains("<if"));
        Assert.assertTrue("应包含 name = #{name}", output.contains("name = #{name}"));
    }

    // ==================== SET 域形式1 ====================

    @Test
    public void test41_setForm1Condition() {
        String input = "update t_user set\n  #name = :name\nwhere id = :id";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <set>", output.contains("<set>"));
        Assert.assertTrue("应包含 <if>", output.contains("<if"));
        Assert.assertTrue("应包含 name = #{name}", output.contains("name = #{name}"));
    }

    // ==================== where[body] 边界限定 ====================

    @Test
    public void test42_whereBracketBasic() {
        String input = "select * from t_user where[id = :id] order by id";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <where>", output.contains("<where>"));
        Assert.assertTrue("应包含 </where>", output.contains("</where>"));
        Assert.assertTrue("应包含 id = #{id}", output.contains("id = #{id}"));
        Assert.assertTrue("order by 应在 </where> 后", output.contains("</where> order by"));
    }

    @Test
    public void test43_whereBracketWithCondition() {
        String input = "select * from t_user where[id = :id #[and name = :name]] order by id";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <where>", output.contains("<where>"));
        Assert.assertTrue("应包含 <if>", output.contains("<if"));
        Assert.assertTrue("order by 应在 </where> 后", output.contains("</where> order by"));
    }

    @Test
    public void test44_whereBracketWithUnion() {
        String input = "select * from t_user where[id = :id] union select * from t_order where[user_id = :userId]";
        String output = this.scanner.process(input);
        int whereCount = this.countOccurrences(output, "<where>");
        Assert.assertEquals("应有 2 个 <where> 标签", 2, whereCount);
        Assert.assertTrue("union 应在 </where> 外", output.contains("</where> union"));
    }

    @Test
    public void test45_whereBracketNestedBrackets() {
        String input = "select * from t_user where[id = :id #[and name = :name #[and age > :age]]]";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <where>", output.contains("<where>"));
        int ifCount = this.countOccurrences(output, "<if");
        Assert.assertTrue("应有 2 个嵌套 <if>", ifCount >= 2);
    }

    @Test(expected = MybatisgxException.class)
    public void test46_whereBracketNotClosed() {
        String input = "select * from t_user where[id = :id";
        this.scanner.process(input);
    }

    // ==================== where 无边界 + 子句关键字关闭 ====================

    @Test
    public void test47_whereOrderByCloses() {
        String input = "select * from t_user where #[id = :id] order by id";
        String output = this.scanner.process(input);
        Assert.assertTrue("order by 应在 </where> 后", output.contains("</where> order by"));
    }

    @Test
    public void test48_whereGroupByCloses() {
        String input = "select * from t_user where #[dept = :dept] group by dept having count(*) > 1";
        String output = this.scanner.process(input);
        Assert.assertTrue("group by 应在 </where> 后", output.contains("</where> group by"));
    }

    @Test
    public void test49_whereUnionCloses() {
        String input = "select * from t_user where id = :id union select * from t_order where user_id = :userId";
        String output = this.scanner.process(input);
        Assert.assertTrue("</where> 后应有 union", output.contains("</where>") && output.contains("union"));
        Assert.assertTrue("union 应在第一个 </where> 之后",
                output.indexOf("union") > output.indexOf("</where>"));
        int whereCount = this.countOccurrences(output, "<where>");
        Assert.assertEquals("应有 2 个 <where> 标签", 2, whereCount);
    }

    @Test
    public void test50_whereLimitCloses() {
        String input = "select * from t_user where #[name = :name] limit 10";
        String output = this.scanner.process(input);
        Assert.assertTrue("limit 应在 </where> 后", output.contains("</where> limit"));
    }

    @Test
    public void test51_stringLiteralKeywordNotClose() {
        String input = "select * from t_user where name = 'order by something'";
        String output = this.scanner.process(input);
        Assert.assertTrue("字符串内 order by 不触发关闭", output.contains("'order by something'"));
    }

    @Test
    public void test52_orderCodeNotClose() {
        String input = "select * from t_user where #[order_code = :code]";
        String output = this.scanner.process(input);
        Assert.assertTrue("order_code 不应误触发 order by 关闭",
                !output.contains("</where> order") || output.contains("order_code"));
    }

    // ==================== set[body] 边界限定 ====================

    @Test
    public void test53_setBracket() {
        String input = "update t_user set[#[name = :name], #[age = :age]] where id = :id";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <set>", output.contains("<set>"));
        Assert.assertTrue("应包含 </set>", output.contains("</set>"));
        Assert.assertTrue("应包含 <where>", output.contains("<where>"));
    }

    // ==================== where 无边界到末尾关闭 ====================

    @Test
    public void test54_whereToEndNoClause() {
        String input = "select * from t_user where id = :id";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <where>", output.contains("<where>"));
        Assert.assertTrue("应包含 </where>", output.contains("</where>"));
        Assert.assertTrue("应包含 id = #{id}", output.contains("id = #{id}"));
    }

    // ==================== for update 关闭 WHERE 域 ====================

    @Test
    public void test55_forUpdateClosesWhere() {
        String input = "select * from t_user where id = :id for update";
        String output = this.scanner.process(input);
        Assert.assertTrue("</where> 应在 for update 前", output.contains("</where>for update"));
    }

    @Test
    public void test56_forUpdateNowait() {
        String input = "select * from t_user where id = :id for update nowait";
        String output = this.scanner.process(input);
        Assert.assertTrue("</where> 应在 for update 前", output.contains("</where>for update"));
        Assert.assertTrue("nowait 应原样输出", output.contains("nowait"));
    }

    // ==================== minus 不触发 WHERE 域关闭 ====================

    @Test
    public void test57_minusNotCloseWhere() {
        String input = "select * from t_user where id = :id minus select * from t_order where id = :id";
        String output = this.scanner.process(input);
        Assert.assertTrue("minus 不应触发 WHERE 域关闭，where 应包到末尾", output.contains("<where>"));
        Assert.assertFalse("minus 不应是子句关键字", output.contains("</where> minus"));
    }

    // ==================== 辅助方法 ====================

    private int countOccurrences(String str, String sub) {
        int count = 0;
        int idx = 0;
        while ((idx = str.indexOf(sub, idx)) != -1) {
            count++;
            idx += sub.length();
        }
        return count;
    }

    // ==================== in (:list) 括号语法 ====================

    @Test
    public void test58_inParenSimpleList() {
        String input = "select * from t_user where id in (:idList)";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <foreach", output.contains("<foreach"));
        Assert.assertTrue("collection 应为 idList", output.contains("collection=\"idList\""));
        Assert.assertTrue("应包含 #{item}", output.contains("#{item}"));
    }

    @Test
    public void test59_inParenSimpleListWithSpaces() {
        String input = "select * from t_user where id in ( :idList )";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <foreach", output.contains("<foreach"));
        Assert.assertTrue("collection 应为 idList", output.contains("collection=\"idList\""));
        Assert.assertTrue("应包含 #{item}", output.contains("#{item}"));
    }

    @Test
    public void test60_inParenInConditionBody() {
        String input = "select * from t_user where #[id in (:idList)]";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <if>", output.contains("<if"));
        Assert.assertTrue("应包含 <foreach", output.contains("<foreach"));
        Assert.assertTrue("test 应包含 isNotEmpty(idList)", output.contains("isNotEmpty(idList)"));
    }

    @Test
    public void test61_inParenInConditionBodyWithSpaces() {
        String input = "select * from t_user where #[id in ( :idList )]";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <if>", output.contains("<if"));
        Assert.assertTrue("应包含 <foreach", output.contains("<foreach"));
        Assert.assertTrue("collection 应为 idList", output.contains("collection=\"idList\""));
    }

    @Test
    public void test62_form1InParen() {
        String input = "select * from t_user where\n  #id in (:idList)";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <if>", output.contains("<if"));
        Assert.assertTrue("应包含 <foreach", output.contains("<foreach"));
        Assert.assertTrue("应包含 isNotEmpty(idList)", output.contains("isNotEmpty(idList)"));
    }

    @Test
    public void test63_guardInParen() {
        String input = "select * from t_user where #if(idList != null)[id in (:idList)]";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <if test=\"idList != null\">", output.contains("idList != null"));
        Assert.assertTrue("应包含 <foreach", output.contains("<foreach"));
    }

    // ==================== in #{list} 原样透传 ====================

    @Test
    public void test64_inHashParamPassthrough() {
        String input = "select * from t_user where id in #{idList}";
        String output = this.scanner.process(input);
        Assert.assertFalse("in #{idList} 不应翻译为 foreach", output.contains("<foreach"));
        Assert.assertTrue("应原样保留 #{idList}", output.contains("#{idList}"));
    }

    @Test
    public void test65_inParenHashParamPassthrough() {
        String input = "select * from t_user where id in (#{idList})";
        String output = this.scanner.process(input);
        Assert.assertFalse("in (#{idList}) 不应翻译为 foreach", output.contains("<foreach"));
        Assert.assertTrue("应原样保留 #{idList}", output.contains("#{idList}"));
    }

    // ==================== => 右边禁止 #{} ====================

    @Test(expected = MybatisgxException.class)
    public void test66_arrowRightNoHashParam() {
        String input = "select * from t_user where id in (item:idList)=>#{item.id}";
        this.scanner.process(input);
    }

    // ==================== 复杂 IN 空格容忍 ====================

    @Test
    public void test67_complexInWhitespaceTolerance() {
        String input = "select * from t_user where id in ( item : idList ) =>$item.id";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <foreach", output.contains("<foreach"));
        Assert.assertTrue("item 应为自定义名", output.contains("item=\"item\""));
        Assert.assertTrue("应包含 #{item.id}", output.contains("#{item.id}"));
    }

    @Test
    public void test68_arrowWhitespaceTolerance() {
        String input = "select * from t_user where id in (item:idList) => $item.id";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <foreach", output.contains("<foreach"));
        Assert.assertTrue("应包含 #{item.id}", output.contains("#{item.id}"));
    }

    // ==================== 降级 position 恢复 ====================

    @Test
    public void test69_fallbackPositionRestore() {
        String input = "select * from t_user where id in something";
        String output = this.scanner.process(input);
        Assert.assertFalse("不应包含 foreach", output.contains("<foreach"));
        Assert.assertTrue("应保留 something", output.contains("something"));
    }

    // ==================== where [body] / set [body] 空格容忍 ====================

    @Test
    public void test70_whereBracketWithSpace() {
        String input = "select * from t_user where [id = :id] order by id";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <where>", output.contains("<where>"));
        Assert.assertTrue("应包含 </where>", output.contains("</where>"));
        Assert.assertTrue("order by 应在 </where> 后", output.contains("</where> order by"));
    }

    @Test
    public void test71_setBracketWithSpace() {
        String input = "update t_user set [#[name = :name]] where id = :id";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <set>", output.contains("<set>"));
        Assert.assertTrue("应包含 </set>", output.contains("</set>"));
        Assert.assertTrue("应包含 <where>", output.contains("<where>"));
    }

    @Test
    public void test71_whereBracketLikePatternEmitsBindReference() {
        String input = "select * from t_user where[name like %:name%]";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <bind", output.contains("<bind"));
        Assert.assertTrue("应包含 _like_name", output.contains("_like_name"));
        Assert.assertTrue("LIKE 右值应引用 bind 变量", output.contains("#{_like_name}"));
    }

    @Test
    public void test71_whereBracketConditionConnectors() {
        String input = "select * from t_user where[id = :id #[and name = :name] #[or status = :status]]";
        String output = this.scanner.process(input);
        Assert.assertTrue("and 应保留在条件体内", output.contains("and name = #{name}"));
        Assert.assertTrue("or 应保留在条件体内", output.contains("or status = #{status}"));
    }

    // ==================== guard 表达式 trim ====================

    @Test
    public void test72_guardTrim() {
        String input = "select * from t_user where #if( :age > 1 )[age = :age]";
        String output = this.scanner.process(input);
        Assert.assertTrue("guard 应为 age &gt; 1（trim 后无空格并转义）", output.contains("age &gt; 1"));
        Assert.assertTrue("body 应为 age = #{age}", output.contains("age = #{age}"));
    }

    // ==================== v5 新增：#and / #or 行首前缀 ====================

    @Test
    public void test73_andPrefixLineStart() {
        String input = "select * from t_user where\n  #id = :id\n  #and name = :name";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含两个 <if>", this.countOccurrences(output, "<if") >= 2);
        Assert.assertTrue("第一个 <if> test 含 isNotEmpty(id)", output.contains("isNotEmpty(id)"));
        Assert.assertTrue("第二个 <if> 含 and name = #{name}", output.contains("and name = #{name}"));
        Assert.assertTrue("第二个 <if> test 含 isNotEmpty(name)", output.contains("isNotEmpty(name)"));
    }

    @Test
    public void test74_orPrefixLineStart() {
        String input = "select * from t_user where\n  #id = :id\n  #or status = :status";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含两个 <if>", this.countOccurrences(output, "<if") >= 2);
        Assert.assertTrue("第二个 <if> 含 or status = #{status}", output.contains("or status = #{status}"));
    }

    @Test
    public void test75_andPrefixWithLike() {
        String input = "select * from t_user where\n  #id = :id\n  #and name like %:name%";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <bind", output.contains("<bind"));
        Assert.assertTrue("应包含 and name like", output.contains("and name like"));
    }

    @Test
    public void test76_andPrefixWithInClause() {
        String input = "select * from t_user where\n  #id = :id\n  #and dept_id in :deptIdList";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <foreach", output.contains("<foreach"));
        Assert.assertTrue("应包含 and dept_id in", output.contains("and dept_id in"));
    }

    @Test(expected = MybatisgxException.class)
    public void test77_andPrefixNotAtLineStart() {
        String input = "select * from t_user where #and name = :name";
        this.scanner.process(input);
    }

    @Test(expected = MybatisgxException.class)
    public void test78_orPrefixNotAtLineStart() {
        String input = "select * from t_user where #or status = :status";
        this.scanner.process(input);
    }

    // ==================== v5 新增：形式1必须独占一行 ====================

    @Test(expected = MybatisgxException.class)
    public void test79_form1NotAtLineStart() {
        String input = "select * from t_user where #id = :id";
        this.scanner.process(input);
    }

    @Test
    public void test80_form1AtLineStart() {
        String input = "select * from t_user where\n  #id = :id";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <if>", output.contains("<if"));
        Assert.assertTrue("应包含 isNotEmpty(id)", output.contains("isNotEmpty(id)"));
    }

    @Test(expected = MybatisgxException.class)
    public void test81_form1InlineOrReportsError() {
        String input = "select * from t_user where\n  #id = :id or status = :status";
        this.scanner.process(input);
    }

    // ==================== v5 新增：复杂 IN 外层括号包裹 ====================

    @Test
    public void test82_complexInWithOuterParen() {
        String input = "select * from t_user where id in ((item:idList)=>$item.id)";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <foreach", output.contains("<foreach"));
        Assert.assertTrue("item 应为自定义名", output.contains("item=\"item\""));
        Assert.assertTrue("应包含 #{item.id}", output.contains("#{item.id}"));
    }

    @Test
    public void test83_complexInOuterParenWithSpaces() {
        String input = "select * from t_user where id in ( ( item : idList ) => $item.id )";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <foreach", output.contains("<foreach"));
        Assert.assertTrue("应包含 #{item.id}", output.contains("#{item.id}"));
    }

    @Test
    public void test84_complexInOuterParenInCondition() {
        String input = "select * from t_user where #[id in ((item:idList)=>$item.id)]";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <if>", output.contains("<if"));
        Assert.assertTrue("应包含 <foreach", output.contains("<foreach"));
        Assert.assertTrue("应包含 #{item.id}", output.contains("#{item.id}"));
    }

    // ==================== v5 新增：条件节点块内禁止 #{} ====================

    @Test(expected = MybatisgxException.class)
    public void test85_hashParamInConditionNode() {
        String input = "select * from t_user where #[id = #{id}]";
        this.scanner.process(input);
    }

    @Test(expected = MybatisgxException.class)
    public void test86_hashParamInGuardConditionNode() {
        String input = "select * from t_user where #if(type = 1)[id = #{id}]";
        this.scanner.process(input);
    }

    // ==================== v5 新增：条件节点块内禁止 ${} ====================

    @Test(expected = MybatisgxException.class)
    public void test87_dollarBraceInConditionNode() {
        String input = "select * from t_user where #[id = ${id}]";
        this.scanner.process(input);
    }

    @Test(expected = MybatisgxException.class)
    public void test88_dollarBraceInGuardConditionNode() {
        String input = "select * from t_user where #if(type = 1)[id = ${id}]";
        this.scanner.process(input);
    }

    // ==================== v5 新增：条件节点块内禁止 XML 标签 ====================

    @Test(expected = MybatisgxException.class)
    public void test89_xmlTagInConditionNode() {
        String input = "select * from t_user where #[<if test=\"id != null\">id = :id</if>]";
        this.scanner.process(input);
    }

    // ==================== v5 新增：=> 右边禁止 ${} ====================

    @Test(expected = MybatisgxException.class)
    public void test90_arrowRightDollarBrace() {
        String input = "select * from t_user where id in (item:idList)=>${item.id}";
        this.scanner.process(input);
    }

    // ==================== v5 新增：条件节点块内 #and/#or 报错 ====================

    @Test(expected = MybatisgxException.class)
    public void test91_andPrefixInConditionNode() {
        String input = "select * from t_user where #[id = :id\n  #and name = :name]";
        this.scanner.process(input);
    }

    @Test(expected = MybatisgxException.class)
    public void test92_orPrefixInConditionNode() {
        String input = "select * from t_user where #if(type = 1)[id = :id\n  #or name = :name]";
        this.scanner.process(input);
    }

    @Test
    public void test93_nestedConditionAsAlternative() {
        // 正确替代：嵌套 #[and ...]
        String input = "select * from t_user where #[id = :id #[and name = :name]]";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含嵌套 <if>", this.countOccurrences(output, "<if") >= 2);
    }

    // ==================== v5 新增：参数收集只收直接子级 ====================

    @Test
    public void test94_paramNoBubbleSingleLayer() {
        // 单层条件体收集直接参数
        String input = "select * from t_user where #[id = :id and name = :name]";
        String output = this.scanner.process(input);
        Assert.assertTrue("test 应包含 isNotEmpty(id) 和 isNotEmpty(name)",
                output.contains("isNotEmpty(id)") && output.contains("isNotEmpty(name)"));
    }

    @Test
    public void test95_paramNoBubbleNested() {
        // 嵌套条件体参数不冒泡
        String input = "select * from t_user where #[id = :id #[and name = :name]]";
        String output = this.scanner.process(input);
        // 外层 <if> 的 test 只包含 id
        Assert.assertTrue("外层 test 应包含 isNotEmpty(id)", output.contains("isNotEmpty(id)"));
        // 内层 <if> 的 test 包含 name
        Assert.assertTrue("内层 test 应包含 isNotEmpty(name)", output.contains("isNotEmpty(name)"));
        // 外层 test 不应包含 name（因为参数不冒泡）
        int firstIfIdx = output.indexOf("<if");
        String firstIf = output.substring(firstIfIdx, output.indexOf("</if>", firstIfIdx) + 6);
        Assert.assertFalse("外层 if 内不应同时包含 isNotEmpty(id) 和 isNotEmpty(name)（参数不冒泡）",
                firstIf.contains("isNotEmpty(id) and isNotEmpty(name)"));
    }

    @Test
    public void test96_paramNoBubbleThreeLevels() {
        // 三层嵌套参数不冒泡
        String input = "select * from t_user where #[id = :id #[and name = :name #[and age = :age]]]";
        String output = this.scanner.process(input);
        int ifCount = this.countOccurrences(output, "<if");
        Assert.assertTrue("应有 3 个 <if> 标签", ifCount >= 3);
    }

    @Test
    public void test97_guardNoBubble() {
        // 有 guard 条件体不冒泡
        String input = "select * from t_user where #if(:type = 1)[category = :category #[and tag = :tag]]";
        String output = this.scanner.process(input);
        Assert.assertTrue("外层 test 应为 type = 1", output.contains("type = 1"));
        Assert.assertTrue("内层 test 应包含 isNotEmpty(tag)", output.contains("isNotEmpty(tag)"));
    }

    @Test
    public void test98_noParamConditionTestTrue() {
        // 无参数条件体 test 为 true
        String input = "select * from t_user where #[1 = 1]";
        String output = this.scanner.process(input);
        Assert.assertTrue("test 应为 true", output.contains("test=\"true\""));
    }

    // ==================== v5 新增：条件范围块内 #{}/${}/<xml> 原样保留 ====================

    @Test
    public void test99_hashParamInScopeBlock() {
        // 条件范围块内 #{param} 原样保留
        String input = "select * from t_user where id = #{id}";
        String output = this.scanner.process(input);
        Assert.assertTrue("#{id} 应原样保留", output.contains("#{id}"));
    }

    @Test
    public void test100_dollarBraceInScopeBlock() {
        // 条件范围块内 ${param} 原样保留
        String input = "select * from t_user where id = ${id}";
        String output = this.scanner.process(input);
        Assert.assertTrue("${id} 应原样保留", output.contains("${id}"));
    }

    @Test
    public void test101_xmlTagInScopeBlock() {
        // 条件范围块内 XML 标签原样透传
        String input = "select * from t_user where id in :idList and <if test=\"id != null\">id = #{id}</if>";
        String output = this.scanner.process(input);
        Assert.assertTrue("XML if 标签应原样保留", output.contains("<if test=\"id != null\">"));
    }

    // ==================== 智能 < 判断：SQL 比较运算符 vs XML 标签 ====================

    @Test
    public void test102_sqlLessThanNumber() {
        // WHERE 域中 age < 18，< 后跟空格+数字，应为 SQL 比较运算符
        String input = "select * from t_user where age < 18";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <where>", output.contains("<where>"));
        Assert.assertTrue("age < 18 应转义为 &lt;", output.contains("age &lt; 18"));
    }

    @Test
    public void test103_sqlLessThanParamRef() {
        // WHERE 域中 age < :minAge，< 后跟空格+:param
        String input = "select * from t_user where age < :minAge";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <where>", output.contains("<where>"));
        Assert.assertTrue("age < 应转义为 &lt;", output.contains("age &lt;"));
        Assert.assertTrue(":minAge 应转为 #{minAge}", output.contains("#{minAge}"));
    }

    @Test
    public void test104_sqlLessThanInWhereBounded() {
        // WHERE_BOUNDED 域中 score < 100
        String input = "select * from t_user where[score < 100] order by id";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <where>", output.contains("<where>"));
        Assert.assertTrue("score < 100 应转义为 &lt;", output.contains("score &lt; 100"));
    }

    @Test
    public void test105_xmlIfTagStillRecognized() {
        // <if test="..."> 仍被识别为 XML 标签（向后兼容）
        String input = "select * from t_user where id = :id and <if test=\"id != null\">id = #{id}</if>";
        String output = this.scanner.process(input);
        Assert.assertTrue("XML if 标签应原样保留", output.contains("<if test=\"id != null\">"));
        Assert.assertTrue("</if> 应原样保留", output.contains("</if>"));
    }

    @Test
    public void test106_xmlCloseIfTagStillRecognized() {
        // </if> 闭合标签仍被识别
        String input = "select * from t_user where <if test=\"id != null\">id = #{id}</if>";
        String output = this.scanner.process(input);
        Assert.assertTrue("XML if 标签应原样保留", output.contains("<if test=\"id != null\">"));
        Assert.assertTrue("</if> 应原样保留", output.contains("</if>"));
    }

    @Test
    public void test107_mixedSqlLessThanAndXmlTag() {
        // WHERE 域中混合 SQL 比较和 XML 标签
        String input = "select * from t_user where age < :maxAge and <if test=\"id != null\">id = #{id}</if>";
        String output = this.scanner.process(input);
        Assert.assertTrue("age < 应转义为 &lt;", output.contains("age &lt;"));
        Assert.assertTrue(":maxAge 应转为 #{maxAge}", output.contains("#{maxAge}"));
        Assert.assertTrue("XML if 标签应原样保留", output.contains("<if test=\"id != null\">"));
    }

    @Test
    public void test108_sqlLessThanNoSpace() {
        // age<18 无空格紧贴，< 后跟数字，应转义为 &lt;
        String input = "select * from t_user where age<18";
        String output = this.scanner.process(input);
        Assert.assertTrue("age<18 应转义为 &lt;", output.contains("age&lt;18"));
    }

    @Test
    public void test109_xmlTagInNormalDomain() {
        // NORMAL 域中 <if> 标签正常透传
        String input = "select * from t_user <if test=\"true\">where id = :id</if>";
        String output = this.scanner.process(input);
        Assert.assertTrue("XML if 标签应原样保留", output.contains("<if test=\"true\">"));
    }

    @Test
    public void test110_sqlLessThanInSetDomain() {
        // SET 域中 < 作为 SQL 比较运算符
        String input = "update t_user set #[age < :maxAge] where id = :id";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <set>", output.contains("<set>"));
        Assert.assertTrue("age &lt; 应转义输出", output.contains("age &lt;"));
        Assert.assertTrue(":maxAge 应转为 #{maxAge}", output.contains("#{maxAge}"));
    }

    // ==================== 复杂 IN 外层括号独立测试 ====================

    @Test
    public void test111_complexInOuterParenSingleBracket() {
        // in ((item:idList)=>$item.id) 外层括号被消费，foreach 生成单层括号
        String input = "select * from t_user where id in ((item:idList)=>$item.id)";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <foreach", output.contains("<foreach"));
        Assert.assertTrue("item 应为自定义名", output.contains("item=\"item\""));
        Assert.assertTrue("collection 应为 idList", output.contains("collection=\"idList\""));
        Assert.assertTrue("应包含 #{item.id}", output.contains("#{item.id}"));
        // 验证没有多余外层括号：输出中 "in" 后面直接跟 <foreach
        Assert.assertTrue("in 后应直接跟 <foreach", output.contains("in <foreach"));
    }

    @Test
    public void test112_complexInOuterParenWithSpaces() {
        // in (( item : idList ) => $item.id ) 空格容忍 + 外层括号
        String input = "select * from t_user where id in (( item : idList ) => $item.id )";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <foreach", output.contains("<foreach"));
        Assert.assertTrue("应包含 #{item.id}", output.contains("#{item.id}"));
        Assert.assertTrue("in 后应直接跟 <foreach", output.contains("in <foreach"));
    }

    // ==================== guard 表达式转义 ====================

    @Test
    public void test113_guardLtEscape() {
        // guard 中 < 应转义为 &lt;
        String input = "select * from t_user where #if(:age < 18)[name = :name]";
        String output = this.scanner.process(input);
        Assert.assertTrue("guard 应转义 < 为 &lt;", output.contains("age &lt; 18"));
    }

    @Test
    public void test114_guardGtEscape() {
        // guard 中 > 应转义为 &gt;
        String input = "select * from t_user where #if(:age > 2)[name = :name]";
        String output = this.scanner.process(input);
        Assert.assertTrue("guard 应转义 > 为 &gt;", output.contains("age &gt; 2"));
    }

    @Test
    public void test115_guardAndEscape() {
        // guard 中 && 应转为 and
        String input = "select * from t_user where #if(:age > 2 && :age < 18)[name = :name]";
        String output = this.scanner.process(input);
        Assert.assertTrue("guard 应转 && 为 and", output.contains("age &gt; 2 and age &lt; 18"));
    }

    @Test
    public void test116_guardOrEscape() {
        // guard 中 || 应转为 or
        String input = "select * from t_user where #if(:age > 2 || :age < 0)[name = :name]";
        String output = this.scanner.process(input);
        Assert.assertTrue("guard 应转 || 为 or", output.contains("age &gt; 2 or age &lt; 0"));
    }

    // ==================== body 内容转义 ====================

    @Test
    public void test117_bodyLtEscape() {
        // body 中 < 应转义为 &lt;
        String input = "select * from t_user where #[age < :maxAge]";
        String output = this.scanner.process(input);
        Assert.assertTrue("body 应转义 < 为 &lt;", output.contains("age &lt;"));
    }

    @Test
    public void test118_bodyGtEscape() {
        // body 中 > 应转义为 &gt;
        String input = "select * from t_user where #[age > :minAge]";
        String output = this.scanner.process(input);
        Assert.assertTrue("body 应转义 > 为 &gt;", output.contains("age &gt;"));
    }

    // ==================== SET 域 5 种逗号写法 ====================

    @Test
    public void test119_setCommaForm1LineStart() {
        // 场景1：#,age = :age（形式1 逗号前缀，独占一行）
        String input = "update t_user set\n  #name = :name\n  #,age = :age\nwhere id = :id";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <set>", output.contains("<set>"));
        Assert.assertTrue("应包含 <if>", output.contains("<if"));
        Assert.assertTrue("age 条件体应带逗号前缀", output.contains(", age = #{age}"));
    }

    @Test
    public void test120_setCommaAfterCondition() {
        // 场景2：#name = :name, 逗号在条件体末尾
        String input = "update t_user set\n  #name = :name,\n  #age = :age\nwhere id = :id";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <set>", output.contains("<set>"));
        Assert.assertTrue("name 条件体末尾应有逗号", output.contains("name = #{name},"));
    }

    @Test
    public void test121_setCommaBetweenBrackets() {
        // 场景3：#[name = :name], #[age = :age]
        String input = "update t_user set #[name = :name], #[age = :age] where id = :id";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <set>", output.contains("<set>"));
        Assert.assertTrue("应包含 <if>", output.contains("<if"));
        Assert.assertTrue("name = #{name}", output.contains("name = #{name}"));
        Assert.assertTrue("age = #{age}", output.contains("age = #{age}"));
    }

    @Test
    public void test122_setCommaInsideFirstBracket() {
        // 场景4：#[name = :name,] #[age = :age]
        String input = "update t_user set #[name = :name,] #[age = :age] where id = :id";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <set>", output.contains("<set>"));
        Assert.assertTrue("name = #{name},", output.contains("name = #{name},"));
    }

    @Test
    public void test123_setCommaInsideSecondBracket() {
        // 场景5：#[name = :name] #[,age = :age]
        String input = "update t_user set #[name = :name] #[,age = :age] where id = :id";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <set>", output.contains("<set>"));
        Assert.assertTrue("age = #{age}", output.contains("age = #{age}"));
        // 验证逗号+age在 ifContent 中（body 内容原样保留，空格来自 ifTag 的 "> " 前缀）
        Assert.assertTrue("逗号前缀 age 应在 if 标签体内，输出: " + output, output.contains("> ,age = #{age}"));
    }

    // ==================== v6 新增：#choose 容器语法 ====================

    @Test
    public void test124_chooseBasic() {
        String input = "select * from t_user where #choose[ #when(type == 'vip')[salary > :minSalary] #otherwise[status = :status] ]";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <choose>", output.contains("<choose>"));
        Assert.assertTrue("应包含 <when test=\"type == 'vip'\">", output.contains("<when test=\"type == 'vip'\">"));
        Assert.assertTrue("应包含 salary &gt; #{minSalary}", output.contains("salary &gt; #{minSalary}"));
        Assert.assertTrue("应包含 <otherwise>", output.contains("<otherwise>"));
        Assert.assertTrue("应包含 status = #{status}", output.contains("status = #{status}"));
        Assert.assertTrue("应包含 </choose>", output.contains("</choose>"));
    }

    @Test
    public void test125_chooseMultipleWhen() {
        String input = "select * from t_user where #choose[ #when(a == 1)[x = :x] #when(a == 2)[y = :y] #otherwise[z = :z] ]";
        String output = this.scanner.process(input);
        Assert.assertTrue("应有至少 2 个 when", this.countOccurrences(output, "<when ") >= 2);
        Assert.assertTrue("应包含 <otherwise>", output.contains("<otherwise>"));
        Assert.assertTrue("应包含 x = #{x}", output.contains("x = #{x}"));
        Assert.assertTrue("应包含 y = #{y}", output.contains("y = #{y}"));
    }

    @Test
    public void test126_chooseNoOtherwise() {
        String input = "select * from t_user where #choose[ #when(type == 'vip')[salary > :minSalary] ]";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <choose>", output.contains("<choose>"));
        Assert.assertFalse("不应包含 <otherwise>", output.contains("<otherwise>"));
    }

    @Test
    public void test127_chooseBodyReuseRules() {
        // body 复用条件节点块规则：:param / in :list / %:name%
        String input = "select * from t_user where #choose[ #when(type == 'vip')[name like %:name% and id in :idList] ]";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <bind", output.contains("<bind"));
        Assert.assertTrue("应包含 <foreach", output.contains("<foreach"));
    }

    @Test(expected = MybatisgxException.class)
    public void test128_chooseBodyHashParamError() {
        String input = "select * from t_user where #choose[ #when(type == 'vip')[salary > #{minSalary}] ]";
        this.scanner.process(input);
    }

    @Test(expected = MybatisgxException.class)
    public void test129_chooseBodyDollarBraceError() {
        String input = "select * from t_user where #choose[ #when(type == 'vip')[salary > ${minSalary}] ]";
        this.scanner.process(input);
    }

    @Test(expected = MybatisgxException.class)
    public void test130_chooseBodyXmlTagError() {
        String input = "select * from t_user where #choose[ #when(type == 'vip')[<if test=\"x\">salary > :minSalary</if>] ]";
        this.scanner.process(input);
    }

    @Test(expected = MybatisgxException.class)
    public void test131_whenNoGuardError() {
        String input = "select * from t_user where #choose[ #when[salary > :minSalary] ]";
        this.scanner.process(input);
    }

    @Test(expected = MybatisgxException.class)
    public void test132_chooseIllegalContentError() {
        String input = "select * from t_user where #choose[ id = :id ]";
        this.scanner.process(input);
    }

    @Test
    public void test133_nestedChoose() {
        String input = "select * from t_user where #choose[ #when(a == 1)[ #choose[ #when(b == 2)[x = :x] ] ] ]";
        String output = this.scanner.process(input);
        Assert.assertTrue("应有至少 2 个 <choose>", this.countOccurrences(output, "<choose>") >= 2);
        Assert.assertTrue("应包含 x = #{x}", output.contains("x = #{x}"));
    }

    @Test(expected = MybatisgxException.class)
    public void test134_chooseBodyNativeTagError() {
        // 跨体系嵌套：mgxsql #choose body 内出现原生 <if> 标签
        String input = "select * from t_user where #choose[ #when(a == 1)[<if test=\"b\">x = :x</if>] ]";
        this.scanner.process(input);
    }

    @Test
    public void test135_chooseInNormalPassthrough() {
        // NORMAL 域 #choose 当普通字符，不触发容器解析
        String input = "select #choose[ x ] from t_user where id = :id";
        String output = this.scanner.process(input);
        Assert.assertTrue("NORMAL 域 #choose 应原样输出", output.contains("#choose[ x ]"));
        Assert.assertFalse("不应翻译为 <choose>", output.contains("<choose>"));
        Assert.assertTrue("where 域 :id 应正常翻译", output.contains("#{id}"));
    }

    // ==================== v6 新增：<where>/<set>/<trim> 三标签下沉 ====================

    @Test
    public void test136_whereTagDescent() {
        // 场景3：<where> 内 #[…] 翻译
        String input = "select * from user <where> #[name = :name] </where>";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <where>", output.contains("<where>"));
        Assert.assertTrue("#[name] 应翻译为 <if>", output.contains("<if"));
        Assert.assertTrue("应包含 name = #{name}", output.contains("name = #{name}"));
        Assert.assertTrue("应包含 </where>", output.contains("</where>"));
    }

    @Test
    public void test137_setTagDescent() {
        // 场景4：<set> 内 #[…] 翻译
        String input = "update user <set> #[name = :name,] #[age = :age,] </set> where id = :id";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <set>", output.contains("<set>"));
        Assert.assertTrue("应包含 name = #{name},", output.contains("name = #{name},"));
        Assert.assertTrue("应包含 age = #{age},", output.contains("age = #{age},"));
        Assert.assertTrue("应包含 </set>", output.contains("</set>"));
    }

    @Test
    public void test138_trimTagDescent() {
        // 场景2：<trim> 内 #[…] 翻译 + 属性全量透传
        String input = "update user <trim prefix=\"SET\" suffixOverrides=\",\"> #[name = :name,] </trim> where id = :id";
        String output = this.scanner.process(input);
        Assert.assertTrue("trim 属性应原样透传", output.contains("<trim prefix=\"SET\" suffixOverrides=\",\">"));
        Assert.assertTrue("应包含 name = #{name},", output.contains("name = #{name},"));
        Assert.assertTrue("应包含 </trim>", output.contains("</trim>"));
    }

    @Test
    public void test139_containerMixedContent() {
        // 三标签内混合：mgxsql #[…] 与原生 <if>#{}</if> 共存（场景3混合）
        String input = "select * from user <where> #[name = :name] <if test=\"status != null\">and status = #{status}</if> </where>";
        String output = this.scanner.process(input);
        Assert.assertTrue("#[name] 应翻译", output.contains("name = #{name}"));
        Assert.assertTrue("<if> 应原样透传", output.contains("<if test=\"status != null\">and status = #{status}</if>"));
    }

    @Test
    public void test140_containerParamInLike() {
        // 三标签内 :param / in :list / %:name% 翻译
        String input = "select * from user <where> id in :idList and name like %:name% </where>";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <foreach>", output.contains("<foreach"));
        Assert.assertTrue("应包含 <bind", output.contains("<bind"));
    }

    @Test
    public void test141_containerNestedIfNoTranslate() {
        // 三标签内嵌 <if> 整块透传，其内部 :param 不翻译（这里用原生 #{} 不报错）
        String input = "select * from user <where> <if test=\"x\">name = #{name}</if> </where>";
        String output = this.scanner.process(input);
        Assert.assertTrue("<if> 应原样透传", output.contains("<if test=\"x\">name = #{name}</if>"));
    }

    @Test(expected = MybatisgxException.class)
    public void test142_ifTagMgxsqlMarkerError() {
        // 原子性校验：原生 <if> 内出现 #[…] 报错
        String input = "select * from user <where> <if test=\"x\">#[name = :name]</if> </where>";
        this.scanner.process(input);
    }

    @Test
    public void test143_ifTagParamRefPassthrough() {
        // 最小单元块只禁条件节点块（#[/#if(）；<if> 内 :param 原样透传不翻译、不报错
        String input = "select * from user <where> <if test=\"x\">name = :name</if> </where>";
        String output = this.scanner.process(input);
        Assert.assertTrue("<if> 应原样透传，:name 不翻译", output.contains("<if test=\"x\">name = :name</if>"));
    }

    // ==================== v6: #if / #for / #include / #bind / $var ====================

    @Test
    public void test144_ifStandardGuard() {
        // v6: #if(expr)[body] 取代 #(expr)[body]
        String input = "select * from t_user where #if(:age > 2)[age = :age]";
        String output = this.scanner.process(input);
        Assert.assertTrue("guard 去冒号 + > 转义", output.contains("<if test=\"age &gt; 2\"> age = #{age}</if>"));
    }

    @Test
    public void test145_forSimple() {
        // #for 独立迭代指令（脱离 in），简单类型
        String input = "select * from t where status in #for(item:statusList)=>$item";
        String output = this.scanner.process(input);
        Assert.assertTrue("简单 #for 生成 foreach",
                output.contains("<foreach item=\"item\" collection=\"statusList\" open=\"(\" close=\")\" separator=\",\">#{item}</foreach>"));
    }

    @Test
    public void test146_forProperty() {
        // #for 属性访问
        String input = "select * from t where id in #for(item:objs)=>$item.id";
        String output = this.scanner.process(input);
        Assert.assertTrue("#for 属性访问生成 #{item.id}",
                output.contains("<foreach item=\"item\" collection=\"objs\" open=\"(\" close=\")\" separator=\",\">#{item.id}</foreach>"));
    }

    @Test
    public void test147_forComposite() {
        // #for 复合键 [$a,$b] → separator="),("
        String input = "select * from t where (id,type) in #for(item:list)=>[$item.id,$item.type]";
        String output = this.scanner.process(input);
        Assert.assertTrue("复合 #for 用 ),( 分隔",
                output.contains("<foreach item=\"item\" collection=\"list\" open=\"(\" close=\")\" separator=\"),(\">#{item.id},#{item.type}</foreach>"));
    }

    @Test
    public void test148_includeTopLevel() {
        // #include[sqlId] 在 NORMAL 域（顶层）
        String input = "select #include[cols] from t";
        String output = this.scanner.process(input);
        Assert.assertTrue("顶层 #include 生成 <include refid>",
                output.contains("<include refid=\"cols\"/>"));
    }

    @Test
    public void test149_includeInWhere() {
        // #include 在 where 域
        String input = "select * from t where #include[cond] order by id";
        String output = this.scanner.process(input);
        Assert.assertTrue("where 域内 #include", output.contains("<include refid=\"cond\"/>"));
        Assert.assertTrue("where 域内 #include", output.contains("<where>"));
        Assert.assertTrue("where 域内 #include", output.contains("</where>"));
    }

    @Test
    public void test150_bindAndLocalVar() {
        // 显式 #bind + $var 引用
        String input = "select * from t where #bind[age2 = :age + :age] #if(:age != null)[id = $age2]";
        String output = this.scanner.process(input);
        Assert.assertTrue("#bind 去冒号渲染", output.contains("<bind name=\"age2\" value=\"age + age\"/>"));
        Assert.assertTrue("$var 引用渲染 #{age2}", output.contains("id = #{age2}"));
        Assert.assertTrue("guard 去冒号", output.contains("test=\"age != null\""));
    }

    @Test
    public void test151_bindStringLiteral() {
        // #bind value 含字符串字面量
        String input = "select * from t where #bind[p = :code + '_x']";
        String output = this.scanner.process(input);
        Assert.assertTrue("字符串字面量保留", output.contains("<bind name=\"p\" value=\"code + '_x'\"/>"));
    }

    @Test
    public void test152_localVarNotInGuard() {
        // $var 不参与 auto-guard 收集 → test="true"
        String input = "select * from t where #bind[age2 = :a] #[id = $age2]";
        String output = this.scanner.process(input);
        Assert.assertTrue("仅 $var 时 guard 退化为 true",
                output.contains("<if test=\"true\"> id = #{age2}</if>"));
    }

    @Test
    public void test153_inSugarComposite() {
        // in 糖复合 (item:list)=>[$a,$b]
        String input = "select * from t where id in (item:list)=>[$item.id,$item.name]";
        String output = this.scanner.process(input);
        Assert.assertTrue("in 糖复合用 ),( 分隔", output.contains("separator=\"),(\""));
        Assert.assertTrue("in 糖复合值", output.contains("#{item.id},#{item.name}"));
    }

    @Test
    public void test154_bindInIfBody() {
        // body 层 #bind + $var（#if 体内声明并引用）
        String input = "select * from t where #if(:x)[#bind[b = :y] k = $b]";
        String output = this.scanner.process(input);
        Assert.assertTrue("body #bind 渲染", output.contains("<bind name=\"b\" value=\"y\"/>"));
        Assert.assertTrue("body $var 引用", output.contains("k = #{b}"));
    }

    @Test(expected = MybatisgxException.class)
    public void test155_hashParenDeprecated() {
        // #(expr) 已废弃
        this.scanner.process("select * from t where #(age > 2)[age = :age]");
    }

    @Test(expected = MybatisgxException.class)
    public void test156_includeNonStaticRefid() {
        // #include 的 refid 不接受 :param
        this.scanner.process("select #include[:cols] from t");
    }

    @Test(expected = MybatisgxException.class)
    public void test157_bindValueRejectsDollarVar() {
        // #bind value 不接受 $var
        this.scanner.process("select * from t where #bind[c = $a + $b]");
    }

    @Test(expected = MybatisgxException.class)
    public void test158_localVarReferenceBeforeDeclaration() {
        // $var 引用先于声明
        this.scanner.process("select * from t where id = $age2");
    }

    @Test(expected = MybatisgxException.class)
    public void test159_bindDuplicateName() {
        // #bind 名字重复
        this.scanner.process("select * from t where #bind[a = :x] #bind[a = :y]");
    }

    // ==================== v7 新增：SCOPE 域 < > & XML 转义（mgxsql-passthrough-text-split） ====================

    @Test
    public void test160_scopeGreaterThanEscape() {
        // WHERE_BOUNDED 域 score > 100，> 应转义为 &gt;
        String input = "select * from t_user where[score > 100] order by id";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <where>", output.contains("<where>"));
        Assert.assertTrue("score > 100 应转义为 &gt;", output.contains("score &gt; 100"));
    }

    @Test
    public void test161_scopeGreaterThanOrEqualEscape() {
        // WHERE_BOUNDED 域 score >= 60，>= 应转义为 &gt;=
        String input = "select * from t_user where[score >= 60] order by id";
        String output = this.scanner.process(input);
        Assert.assertTrue("score >= 60 应转义为 &gt;=", output.contains("score &gt;= 60"));
    }

    @Test
    public void test162_scopeLessThanOrEqualEscape() {
        // 用户原始 bug 场景：id <= :id，<= 应转义为 &lt;=
        String input = "select * from simple_oto_user_simple AS s where[s.id <= :id]";
        String output = this.scanner.process(input);
        Assert.assertTrue("id <= :id 应转义为 &lt;=", output.contains("id &lt;= #{id}"));
    }

    @Test
    public void test163_scopeNotEqualEscape() {
        // WHERE_BOUNDED 域 id <> :other，<> 应转义为 &lt;&gt;
        String input = "select * from t_user where[id <> :other] order by id";
        String output = this.scanner.process(input);
        Assert.assertTrue("id <> :other 应转义为 &lt;&gt;", output.contains("id &lt;&gt; #{other}"));
    }

    @Test
    public void test164_scopeStringLiteralAmpersandEscape() {
        // 字符串字面量内的 & 应转义为 &amp;（XML round-trip 正确，修复 'Tom & Jerry' 场景）
        String input = "select * from t_user where[name = 'Tom & Jerry']";
        String output = this.scanner.process(input);
        Assert.assertTrue("字符串内 & 应转义为 &amp;", output.contains("'Tom &amp; Jerry'"));
    }

    @Test
    public void test165_ampersandEscapedBeforeLt() {
        // & 必须先于 < 转义，避免 &lt; 中的 & 被二次转义为 &amp;lt;
        String input = "select * from t_user where[a & b < c]";
        String output = this.scanner.process(input);
        Assert.assertTrue("应输出 a &amp; b &lt; c", output.contains("a &amp; b &lt; c"));
        Assert.assertFalse("不应出现 &amp;lt; 双转义", output.contains("&amp;lt;"));
    }

    @Test
    public void test166_conditionBodyStringLiteralEscape() {
        // 条件节点块 body 内字符串字面量的 < 与 & 同样转义（SqlText 统一转义，覆盖 condition-body）
        String input = "select * from t_user where #[name = 'a < b & c']";
        String output = this.scanner.process(input);
        Assert.assertTrue("条件体内字符串 < & 应转义: " + output, output.contains("name = 'a &lt; b &amp; c'"));
    }

    // ==================== v7 新增：where/set 关键字词边界（标识符含 set/where 子串不误判） ====================

    @Test
    public void test167_identifierContainingSetNotMisjudged() {
        // 列名 asset_liability_ratio 内含 "set" 子串，不应误判为 SET 域（用户线上 bug 场景）
        String input = "select a.asset_liability_ratio AS a_1, a.total_assets AS a_2 from t_fundamental AS a"
                + " where a.security_code = :code";
        String output = this.scanner.process(input);
        Assert.assertFalse("asset_liability_ratio 不应误触发 <set> 标签，输出: " + output, output.contains("<set>"));
        Assert.assertTrue("列名 asset_liability_ratio 应完整保留", output.contains("a.asset_liability_ratio AS a_1"));
        Assert.assertTrue("列名 total_assets 应完整保留", output.contains("a.total_assets AS a_2"));
        Assert.assertTrue("真实 where 应翻译为 <where>", output.contains("<where>"));
    }

    @Test
    public void test168_identifierContainingWhereNotMisjudged() {
        // 标识符 elsewhere_id 内含 "where" 子串，不应误判为 WHERE 域
        String input = "select t.elsewhere_id from t_user t where t.id = :id";
        String output = this.scanner.process(input);
        Assert.assertTrue("列名 elsewhere_id 应完整保留", output.contains("t.elsewhere_id"));
        Assert.assertTrue("真实 where 应翻译为 <where>", output.contains("<where>"));
        Assert.assertFalse("不应提前误开 <where> 导致列名截断",
                output.contains("t.else") && !output.contains("t.elsewhere_id"));
    }

    @Test
    public void test169_setDomainIdentifierContainingWhereNotEarlyClose() {
        // SET 域内标识符 wherever_flag 含 "where" 子串，不应提前关闭 <set>（CLOSE_ON_WHERE 分支）
        String input = "update t_user set wherever_flag = :v where id = :id";
        String output = this.scanner.process(input);
        Assert.assertTrue("应包含 <set>", output.contains("<set>"));
        Assert.assertTrue("应包含 </set>", output.contains("</set>"));
        Assert.assertTrue("wherever_flag 应完整保留在 <set> 内，输出: " + output,
                output.contains("wherever_flag = #{v}"));
        Assert.assertTrue("真实 where 应翻译为 <where>", output.contains("<where>"));
    }
}
