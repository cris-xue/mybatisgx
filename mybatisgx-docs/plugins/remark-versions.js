/**
 * 把文档中的版本占位符替换为 src/data/versions.json 中的值。
 * 占位符写法：%%CORE_VERSION%% / %%STARTER_VERSION%%
 * 未定义的占位符会直接抛错，避免拼错后静默漏替换。
 */
const fs = require('node:fs');
const path = require('node:path');

const versions = JSON.parse(
  fs.readFileSync(path.join(__dirname, '..', 'src', 'data', 'versions.json'), 'utf8'),
);

const TOKENS = {
  '%%CORE_VERSION%%': versions.core,
  '%%STARTER_VERSION%%': versions.starter,
};

const LEFT_OVER = /%%[A-Z0-9_]+%%/;

function replaceTokens(value) {
  let result = value;
  for (const token of Object.keys(TOKENS)) {
    const version = TOKENS[token];
    if (!version) {
      throw new Error('[remark-versions] versions.json 缺少 ' + token + ' 对应的版本号');
    }
    result = result.split(token).join(version);
  }
  const unmatched = result.match(LEFT_OVER);
  if (unmatched) {
    throw new Error('[remark-versions] 未定义的版本占位符: ' + unmatched[0]);
  }
  return result;
}

function walk(node) {
  if (!node || typeof node !== 'object') {
    return;
  }
  if (
    typeof node.value === 'string' &&
    (node.type === 'text' || node.type === 'code' || node.type === 'inlineCode')
  ) {
    node.value = replaceTokens(node.value);
  }
  if (Array.isArray(node.children)) {
    node.children.forEach(walk);
  }
}

module.exports = function remarkVersions() {
  return (tree) => walk(tree);
};
