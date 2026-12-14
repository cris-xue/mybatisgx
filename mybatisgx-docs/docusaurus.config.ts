import {themes as prismThemes} from 'prism-react-renderer';
import type {Config} from '@docusaurus/types';
import type * as Preset from '@docusaurus/preset-classic';
import remarkVersions from './plugins/remark-versions';

// This runs in Node.js - Don't use client-side code here (browser APIs, JSX...)

const config: Config = {
  title: 'MyBatisGX',
  tagline: '让代码不被数据库腐蚀 - 持久层逻辑归于 DAO，业务逻辑留在 Service',
  // favicon: 'img/full_logo.png',

  // Future flags, see https://docusaurus.io/docs/api/docusaurus-config#future
  future: {
    v4: true, // Improve compatibility with the upcoming Docusaurus v4
  },

  // Set the production url of your site here
  url: 'http://www.mybatisgx.com',
  // Set the /<baseUrl>/ pathname under which your site is served
  // For GitHub pages deployment, it is often '/<projectName>/'
  baseUrl: '/',

  // GitHub pages deployment config.
  // If you aren't using GitHub pages, you don't need these.
  organizationName: 'cris-xue', // Usually your GitHub org/user name.
  projectName: 'mybatisgx', // Usually your repo name.

  onBrokenLinks: 'throw',

  // Even if you don't use internationalization, you can use this field to set
  // useful metadata like html lang. For example, if your site is Chinese, you
  // may want to replace "en" with "zh-Hans".
  i18n: {
    defaultLocale: 'zh-Hans',
    locales: ['zh-Hans'],
  },

  presets: [
    [
      'classic',
      {
        docs: {
          sidebarPath: './sidebars.ts',
          // 把 %%CORE_VERSION%% / %%STARTER_VERSION%% 替换为 src/data/versions.json 里的值
          remarkPlugins: [remarkVersions],
          // 更新日志只从顶部导航进入，不进文档侧边栏
          async sidebarItemsGenerator({defaultSidebarItemsGenerator, ...args}) {
            const items = await defaultSidebarItemsGenerator(args);
            return items.filter(
              (item) =>
                !(
                  item.type === 'category' &&
                  item.items.some(
                    (child) => child.type === 'doc' && child.id.startsWith('changelog/'),
                  )
                ),
            );
          },
          // Please change this to your repo.
          // Remove this to remove the "edit this page" links.
          editUrl:
            'https://github.com/cris-xue/mybatisgx/mybatisgx-docs/tree/master/',
        },
        blog: {
          showReadingTime: true,
          blogSidebarCount: 'ALL',
          feedOptions: {
            type: ['rss', 'atom'],
            xslt: true,
          },
          // Please change this to your repo.
          // Remove this to remove the "edit this page" links.
          editUrl: 'https://github.com/cris-xue/mybatisgx/mybatisgx-docs/tree/master/',
          // Useful options to enforce blogging best practices
          onInlineTags: 'warn',
          onInlineAuthors: 'warn',
          onUntruncatedBlogPosts: 'warn',
        },
        theme: {
          customCss: './src/css/custom.css',
        },
      } satisfies Preset.Options,
    ],
  ],

  themeConfig: {
    // Replace with your project's social card
    image: 'img/docusaurus-social-card.jpg',
    colorMode: {
      respectPrefersColorScheme: true,
    },
    navbar: {
      title: 'MyBatisGX',
      /*logo: {
        alt: 'MyBatisGX Logo',
        src: 'img/gx_center.svg',
      },*/
      items: [
        {
          type: 'docSidebar',
          sidebarId: 'tutorialSidebar',
          position: 'left',
          label: '文档',
        },
        {to: '/blog', label: '博客', position: 'left'},
        {
          type: 'dropdown',
          label: '更新日志',
          position: 'right',
          items: [
            {type: 'doc', docId: 'changelog/mybatisgx', label: 'MyBatisGX'},
            {
              type: 'doc',
              docId: 'changelog/mybatisgx-spring-boot',
              label: 'Spring Boot Starter',
            },
          ],
        },
        {
          href: 'https://github.com/cris-xue/mybatisgx',
          label: 'GitHub',
          position: 'right',
        },
      ],
    },
    footer: {
      style: 'dark',
      links: [
        {
          title: '文档',
          items: [
            {
              label: '介绍',
              to: '/docs/intro/what-is-mybatisgx',
            },
          ],
        },
        {
          title: '社区',
          items: [
            {
              label: 'GitHub',
              href: 'https://github.com/cris-xue/mybatisgx',
            },
          ],
        },
        {
          title: '更多',
          items: [
            {
              label: '博客',
              to: '/blog',
            },
            {
              label: 'GitHub',
              href: 'https://github.com/cris-xue/mybatisgx',
            },
          ],
        },
      ],
      copyright: `Copyright © ${new Date().getFullYear()} MyBatisGX`,
    },
    prism: {
      theme: prismThemes.github,
      darkTheme: prismThemes.dracula,
    },
  } satisfies Preset.ThemeConfig,
};

export default config;
