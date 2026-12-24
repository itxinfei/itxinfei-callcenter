/**
 * UI 守卫层 —— 与 DESIGN.md 配套，token 违规即报。
 * 存量已清零，severity=error：新增裸值直接拦。
 * 放行目录：src/styles 是 token 定义处，允许字面量。
 */
export default {
  plugins: ['stylelint-less', 'stylelint-declaration-strict-value'],
  ignoreFiles: ['src/styles/**', 'node_modules/**', 'dist/**', '**/*.min.css'],
  overrides: [
    {
      files: ['**/*.vue'],
      customSyntax: 'postcss-html'
    }
  ],
  rules: {
    'scale-unlimited/declaration-strict-value': [
      [
        '/color$/',
        'background',
        'fill',
        'stroke',
        'box-shadow',
        'border-radius',
        'gap',
        'row-gap',
        'column-gap'
      ],
      {
        ignoreValues: [
          'transparent',
          'currentColor',
          'inherit',
          'none',
          'auto',
          'unset',
          'initial',
          '0',
          '0px',
          '100%',
          '50%'
        ],
        severity: 'error',
        message: '禁止裸值：颜色用 var(--xf-*)，间距用 var(--xf-gap*)'
      }
    ],
    'declaration-no-important': [
      true,
      {
        severity: 'error',
        message: '禁止 !important：用组件变量或包一层解决'
      }
    ],
    // 间距与字号：一律 token，出现 px 字面量直接拦（0 / auto / calc / var 不受影响）
    'declaration-property-value-disallowed-list': {
      '/^(margin|padding)(-(top|right|bottom|left))?$/': ['/[0-9]+px/'],
      '/^(gap|row-gap|column-gap|font-size)$/': ['/[0-9]+px/'],
      // border 简写里的裸 hex 由 declaration-strict-value 的 /color$/ 覆盖不到，单独拦
      '/^border(-(top|right|bottom|left))?$/': ['/#[0-9a-fA-F]{3,8}/']
    }
  }
}
