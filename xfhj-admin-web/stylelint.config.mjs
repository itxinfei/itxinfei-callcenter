/**
 * UI 守卫层 —— 与 DESIGN.md 配套，token 违规即报。
 * 迁移期 severity=warning；清零后改 error。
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
        severity: 'warning',
        message: '禁止裸值：颜色用 var(--xf-*)，间距用 var(--xf-gap*)'
      }
    ],
    'declaration-no-important': [
      true,
      {
        severity: 'warning',
        message: '禁止 !important：用组件变量或包一层解决'
      }
    ]
  }
}
