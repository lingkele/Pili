/* PiliL · 演示数据（与设计稿文案逐条对齐） */

export const VIDEOS = [
  // 推荐
  { id: 'v1', title: '把一间8㎡的出租屋，改造成能拍片的工作室', dur: '18:42', up: '一只小满', views: '128.4万', date: '11-28', cover: 'sand', seed: 1, cat: '推荐',
    likes: 68000, coins: 12000, favs: 21000, shares: 1204, comments: 892, danmaku: '1,204',
    desc: '8 平米，一个人，一台相机。用三个月把出租屋改造成能拍片的小工作室，所有家具都能折叠、所有灯都能藏起来。', tags: ['改造', '工作室', '租房'] },
  { id: 'v2', title: '在义乌待了七天，看一颗螺丝变成一台咖啡机', dur: '26:05', up: '厂长老周', views: '96.7万', date: '11-26', cover: 'wine', seed: 2, cat: '推荐',
    likes: 45000, coins: 9800, favs: 15600, shares: 986, comments: 1204, danmaku: '1,984',
    desc: '义乌不只是小商品市场。七天时间，我们跟着一颗螺丝走完了整条产业链，最后它变成了一台能出咖啡的机器。', tags: ['义乌', '制造', '咖啡机'] },
  { id: 'v3', title: '从零手搓机械臂，第七次终于不抖了', dur: '12:33', up: '焊武帝', views: '54.2万', date: '11-25', cover: 'purple', seed: 3, cat: '推荐',
    likes: 32000, coins: 7600, favs: 9800, shares: 754, comments: 623, danmaku: '986',
    desc: '从舵机、铝型材到控制板全部自己来。前六次的抖动都来自同一个地方——直到我把编码器换成了绝对值。', tags: ['机械臂', '硬件', '手搓'] },
  { id: 'v4', title: '深夜食堂｜一个人的关东煮，也要好好吃', dur: '09:47', up: '食贫道', views: '88.1万', date: '11-24', cover: 'sky', seed: 4, cat: '推荐',
    likes: 51000, coins: 8800, favs: 19200, shares: 1102, comments: 736, danmaku: '1,120',
    desc: '萝卜要炖到透明，汤要吊两遍。一个人吃饭，也值得认真对待。', tags: ['关东煮', '深夜食堂', '美食'] },
  { id: 'v5', title: '凌晨四点的水产市场，一场没有观众的拍卖', dur: '18:42', up: '拍点什么', views: '212.4万', date: '11-22', cover: 'teal', seed: 5, cat: '推荐',
    likes: 96000, coins: 21000, favs: 34000, shares: 2410, comments: 1832, danmaku: '2,806',
    desc: '天还没亮，成交已经在手势里完成。我们蹲了四个凌晨，记录下这场没有观众的拍卖。', tags: ['水产', '凌晨', '纪录片'] },
  { id: 'v6', title: '秦岭，中国人的中央山脉', dur: '28:31', up: '阿柴', views: '72.6万', date: '11-20', cover: 'slate', seed: 6, cat: '推荐',
    likes: 42000, coins: 9400, favs: 16800, shares: 1180, comments: 806, danmaku: '1,342',
    desc: '东西一千六百公里，南北气候在此分野。沿着秦岭走了一个月，拍下了这条山脉的四季。', tags: ['秦岭', '山脉', '纪录片'] },
  { id: 'v7', title: '雨林深处的古老文化，山那头还有人', dur: '05:12', up: '山野阿Y', views: '36.8万', date: '11-18', cover: 'sage', seed: 7, cat: '推荐',
    likes: 21000, coins: 4200, favs: 8600, shares: 512, comments: 386, danmaku: '642',
    desc: '山路走到尽头还要再走两个小时。山那头的人，至今保留着几百年前的耕作方式。', tags: ['雨林', '古村落', '人文'] },
  { id: 'v8', title: '把旧相机拆开，重新装成一台', dur: '22:08', up: '修不好的', views: '41.2万', date: '11-16', cover: 'blush', seed: 8, cat: '推荐',
    likes: 26000, coins: 6100, favs: 12400, shares: 690, comments: 522, danmaku: '780',
    desc: '一台 1987 年的旁轴，快门粘滞、测光失灵。拆到最后一颗螺丝，再把它装回去。', tags: ['相机', '维修', '胶片'] },

  // 热门
  { id: 'h1', title: '全国都在等的那场雪，今年下在了这里', dur: '24:10', up: '中国国家地理', views: '312.7万', date: '12-01', cover: 'blue', seed: 9, cat: '热门',
    likes: 128000, coins: 26000, favs: 48000, shares: 3204, comments: 2410, danmaku: '3,806',
    desc: '从北到南，追了半个月的雪线。', tags: ['雪', '冬天', '地理'] },
  { id: 'h2', title: '我把整条街的招牌都拍了一遍', dur: '08:22', up: '城市切片', views: '97.4万', date: '11-30', cover: 'maroon', seed: 10, cat: '热门',
    likes: 56000, coins: 11000, favs: 22000, shares: 1402, comments: 986, danmaku: '1,204',
    desc: '一百二十七块招牌，一半明年就看不到了。', tags: ['招牌', '城市', '摄影'] },
  { id: 'h3', title: '一块钱的早餐，能吃多少样？', dur: '15:03', up: '早餐中国', views: '186.2万', date: '11-29', cover: 'sand', seed: 11, cat: '热门',
    likes: 88000, coins: 16000, favs: 31000, shares: 2210, comments: 1520, danmaku: '2,106',
    desc: '一块钱，在六个城市能买到什么。', tags: ['早餐', '物价', '美食'] },
  { id: 'h4', title: '凌晨三点的急诊室', dur: '32:44', up: '人间世', views: '421.8万', date: '11-27', cover: 'deep', seed: 12, cat: '热门',
    likes: 186000, coins: 42000, favs: 62000, shares: 5102, comments: 3860, danmaku: '4,208',
    desc: '在急诊室待了三十个夜晚。', tags: ['急诊', '医院', '纪实'] },
  { id: 'h5', title: '大学生做的机器人，比我聪明', dur: '12:56', up: '硬核研究所', views: '88.6万', date: '11-25', cover: 'purple', seed: 13, cat: '热门',
    likes: 47000, coins: 9800, favs: 14000, shares: 820, comments: 704, danmaku: '964',
    desc: '一场校内比赛，看到了未来五年的样子。', tags: ['机器人', '大学生', '比赛'] },
  { id: 'h6', title: '我把外婆的菜谱复刻了一遍', dur: '19:28', up: '食贫道', views: '145.3万', date: '11-23', cover: 'green', seed: 14, cat: '热门',
    likes: 72000, coins: 14000, favs: 28000, shares: 1680, comments: 1204, danmaku: '1,806',
    desc: '一本手写菜谱，十二道菜，做了整整一个月。', tags: ['家常菜', '外婆', '美食'] },

  // 影视
  { id: 'm1', title: '十年后重看这部电影，我才看懂', dur: '28:14', up: '影视飓风', views: '210.4万', date: '11-28', cover: 'slate', seed: 15, cat: '影视',
    likes: 96000, coins: 22000, favs: 38000, shares: 2104, comments: 1830, danmaku: '2,406',
    desc: '十年前看的是热闹，十年后看的是自己。', tags: ['电影', '拉片', '影评'] },
  { id: 'm2', title: '一部被低估的国产片，值得再看一遍', dur: '16:40', up: '影迷俱乐部', views: '76.2万', date: '11-26', cover: 'maroon', seed: 16, cat: '影视',
    likes: 38000, coins: 8200, favs: 16000, shares: 902, comments: 720, danmaku: '864',
    desc: '当年票房不到三百万，如今看依然锋利。', tags: ['国产片', '影评'] },
  { id: 'm3', title: '这个长镜头，拍了整整三天', dur: '09:12', up: '电影幕后', views: '132.9万', date: '11-24', cover: 'wine', seed: 17, cat: '影视',
    likes: 62000, coins: 12000, favs: 24000, shares: 1304, comments: 986, danmaku: '1,142',
    desc: '四分钟，一条过，没有剪辑。', tags: ['长镜头', '幕后'] },
  { id: 'm4', title: '今年最好的纪录片，没有之一', dur: '41:05', up: '纪录片之家', views: '98.1万', date: '11-21', cover: 'teal', seed: 18, cat: '影视',
    likes: 46000, coins: 9800, favs: 21000, shares: 1120, comments: 804, danmaku: '1,004',
    desc: '镜头克制到近乎冷漠，但你会在某一刻哭出来。', tags: ['纪录片', '推荐'] },
  { id: 'm5', title: '台词只有三句，却演了二十年', dur: '22:33', up: '老王聊片', views: '54.6万', date: '11-19', cover: 'deep', seed: 19, cat: '影视',
    likes: 28000, coins: 5400, favs: 12000, shares: 620, comments: 486, danmaku: '702',
    desc: '一个配角，三句台词，二十年。', tags: ['表演', '人物'] },
  { id: 'm6', title: '港片里的那些街头，现在还在吗', dur: '18:47', up: '城市切片', views: '63.2万', date: '11-17', cover: 'slate', seed: 20, cat: '影视',
    likes: 31000, coins: 6800, favs: 14000, shares: 806, comments: 610, danmaku: '820',
    desc: '拿着旧剧照，走了一遍那些街道。', tags: ['港片', '城市'] },

  // 知识
  { id: 'k1', title: '为什么天空是蓝的？一口气讲透', dur: '14:22', up: '李永乐老师', views: '328.1万', date: '11-27', cover: 'sky', seed: 21, cat: '知识',
    likes: 142000, coins: 36000, favs: 58000, shares: 4206, comments: 3204, danmaku: '4,608',
    desc: '瑞利散射、偏振、日落为什么是红的。', tags: ['物理', '天空', '科普'] },
  { id: 'k2', title: '用一块木头理解微积分', dur: '21:05', up: '3Blue1Brown', views: '156.7万', date: '11-25', cover: 'sand', seed: 22, cat: '知识',
    likes: 82000, coins: 24000, favs: 46000, shares: 2604, comments: 1420, danmaku: '2,106',
    desc: '把一块木头切成无穷多片。', tags: ['数学', '微积分'] },
  { id: 'k3', title: '量子力学到底在说什么', dur: '35:18', up: '物理所', views: '244.3万', date: '11-22', cover: 'purple', seed: 23, cat: '知识',
    likes: 104000, coins: 28000, favs: 52000, shares: 3206, comments: 2104, danmaku: '3,402',
    desc: '从双缝到退相干，一条主线讲完。', tags: ['量子力学', '物理'] },
  { id: 'k4', title: '中国人为什么爱喝热水', dur: '11:36', up: '硬核研究所', views: '89.4万', date: '11-20', cover: 'green', seed: 24, cat: '知识',
    likes: 44000, coins: 8600, favs: 18000, shares: 1204, comments: 906, danmaku: '1,102',
    desc: '一个生活习惯，背后是一整套公共卫生史。', tags: ['历史', '生活'] },
  { id: 'k5', title: '一颗螺丝是怎么造出来的', dur: '17:52', up: '制造的原理', views: '112.5万', date: '11-18', cover: 'slate', seed: 25, cat: '知识',
    likes: 52000, coins: 11000, favs: 22000, shares: 1402, comments: 820, danmaku: '1,240',
    desc: '从盘条到成品，十七道工序。', tags: ['制造', '螺丝'] },
  { id: 'k6', title: '为什么你总是记不住单词', dur: '08:44', up: '学习观', views: '201.6万', date: '11-15', cover: 'blush', seed: 26, cat: '知识',
    likes: 76000, coins: 16000, favs: 36000, shares: 2204, comments: 1320, danmaku: '1,806',
    desc: '记忆不是重复的次数，是提取的次数。', tags: ['学习', '记忆'] },
];

const map = new Map(VIDEOS.map(v => [v.id, v]));

export function getVideo(id) { return map.get(id) || VIDEOS[0]; }

export const FEATURED = {
  id: 'v-yn',
  title: '我来到了中国最神秘的地方，云南腾冲的山那头有人家',
  up: '盗月社食遇记', upCh: '盗',
  fans: '848.6万粉丝', videos: '712 视频',
  views: '145.1万', danmaku: '7522', date: '2026-11-23 17:05',
  comments: 1237,
  likes: 45000, dislikes: 2086, coins: 24000, favs: 11000, shares: 2733,
  cover: 'maroon', seed: 31,
  desc: '从腾冲城里出发，开了三个小时山路，又走了四十分钟，才到山那头。这里没有信号，没有快递，但有一整套自己的生活。',
  related: ['r1', 'r2', 'r3', 'r4'],
};

export const RELATED = {
  r1: { id: 'r1', title: '6年，我回来了！云南那个村子还在吗', dur: '18:35', up: '盗月社食遇记', date: '2023-05-10', views: '479.8万', danmaku: '7522', cover: 'sage', seed: 32 },
  r2: { id: 'r2', title: '当我相信了云南人的「简单吃一点」…', dur: '06:29', up: '盗月社食遇记', date: '06-10', views: '205.6万', danmaku: '3537', cover: 'sand', seed: 33 },
  r3: { id: 'r3', title: '我买下了北极的船票，踏上前往世界尽头的旅行……', dur: '01:11:24', up: 'Linksphotograph', date: '09-24', views: '498.7万', danmaku: '2.4万', cover: 'deep', seed: 34 },
  r4: { id: 'r4', title: '广西街头8元一碗粉，7种辣椒无限自助', dur: '12:08', up: '盗月社食遇记', date: '10-02', views: '386.2万', danmaku: '1.1万', cover: 'purple', seed: 35 },
};

export const DANMAKU = [
  '这滤镜绝了', '云南的雨季真的很离谱', '民谣一响 我直接破防', '山那头真的有人吗',
  '想去云南了', '这个空镜好美', '此时此刻我在加班', '好想去看看', '前方高能', '这配乐绝了',
  '想去腾冲', '拍得真好', '这地方我去年去过', '云南yyds', '听得我想辞职',
];

export const COMMENTS = [
  {
    id: 'c1', ch: '一', name: '一只小满', text: '这滤镜绝了，云南的雨季真的很离谱。',
    time: '2小时前', likes: 128,
    replies: [
      { ch: '盗', name: '盗月社食遇记', up: true, text: '滤镜是原图，雨季也是真的。', time: '1小时前', likes: 56 },
    ],
  },
  {
    id: 'c2', ch: '山', name: '山野阿Y', text: '民谣一响 我直接破防，去年走过这条线，雨季的云就在脚边。',
    time: '1小时前', likes: 96,
    replies: [
      { ch: '木', name: '木子', text: '同一条线，我十月去的，云海也很顶。', time: '52分钟前', likes: 12 },
      { ch: '拍', name: '拍点什么', text: '求路线，明年想去。', time: '40分钟前', likes: 7 },
    ],
  },
  {
    id: 'c3', ch: '拍', name: '拍点什么', text: '山那头真的有人吗？想去看看。',
    time: '45分钟前', likes: 42, replies: [],
  },
  {
    id: 'c4', ch: '木', name: '木子', text: '第一次知道腾冲还有这样的地方，收藏了慢慢看。',
    time: '30分钟前', likes: 31, replies: [],
  },
  {
    id: 'c5', ch: '灶', name: '老师傅的灶台', text: '看完想去云南住一个月，什么都不干的那种。',
    time: '25分钟前', likes: 24,
    replies: [
      { ch: '一', name: '一只小满', text: '去了就会发现，什么都不干最难。', time: '20分钟前', likes: 9 },
    ],
  },
  {
    id: 'c6', ch: '影', name: '影视飓风', text: '镜头语言很舒服，尤其是那段没有台词的收尾。',
    time: '18分钟前', likes: 18, replies: [],
  },
  {
    id: 'c7', ch: '何', name: '老师好我叫何同学', text: '拍得很好，就是看着有点冷，替你们的相机担心。',
    time: '12分钟前', likes: 11, replies: [],
  },
];

export const FEED = [
  {
    id: 'p1', ch: '影', name: '影视飓风', up: true, time: '2小时前', action: '投稿了视频', kind: '视频',
    text: '在海拔 4200 米蹲了三个晚上，冻到相机自动罢工，但银河还是来了。',
    media: { title: '在海拔 4200 米拍星空，冻到相机罢工', dur: '24:18', meta: '12.8万播放 · 2,406弹幕', cover: 'wine', seed: 41 },
    shares: 326, comments: 482, likes: 2431, liked: false,
  },
  {
    id: 'p2', ch: '何', name: '老师好我叫何同学', up: false, time: '昨天 22:14', action: '发布了图文', kind: '图文',
    text: '工作室的新桌子终于到了。桌面是一整块白蜡木，为了把它搬上六楼，我们拆了两次楼梯扶手。',
    photos: ['sand', 'sage', 'purple'],
    shares: 1204, comments: 908, likes: 11000, liked: false,
  },
  {
    id: 'p3', ch: '绵', name: '绵羊料理', up: false, time: '2天前', action: '转发动态', kind: '图文',
    text: '这个刀工，我练十年也学不会。',
    quote: { ch: '灶', name: '老师傅的灶台', text: '一锅老汤，从凌晨四点吊到中午。' },
    shares: 42, comments: 87, likes: 356, liked: false,
  },
  {
    id: 'p4', ch: '灶', name: '老师傅的灶台', up: false, time: '3天前', action: '投稿了视频', kind: '视频',
    text: '一锅老汤，从凌晨四点吊到中午。',
    media: { title: '8元一碗的牛肉汤，老板卖了三十年', dur: '16:20', meta: '6.4万播放 · 812弹幕', cover: 'maroon', seed: 42 },
    shares: 96, comments: 121, likes: 1892, liked: false,
  },
  {
    id: 'p5', ch: '柴', name: '阿柴不吃鱼', up: false, time: '5天前', action: '发布了动态', kind: '视频',
    text: '把最近看的片子剪了个混剪，第一次用这家的调色，颜色比想象中稳。',
    media: { title: '混剪｜山海之间，2026', dur: '03:18', meta: '2.1万播放 · 142弹幕', cover: 'sky', seed: 43 },
    shares: 18, comments: 9, likes: 96, liked: false,
  },
];

export const HISTORY = [
  { id: 'v6', title: '秦岭，中国人的中央山脉', note: '看到 12:04 · 昨天', progress: 42, cover: 'slate', seed: 6 },
  { id: 'v3', title: '从零手搓机械臂，第七次终于不抖了', note: '看到 11:38 · 3天前', progress: 78, cover: 'purple', seed: 3 },
  { id: 'v5', title: '凌晨四点的水产市场，一场没有观众的拍卖', note: '已看完 · 上周', progress: 100, cover: 'teal', seed: 5 },
];

export const SEARCH_HOT = ['机械臂', '关东煮', '芙莉莲', '城市夜行', '海钓', '义乌 七天', '手搓咖啡机', '秦岭 纪录片'];

export const PROFILE = { name: '阿柴不吃鱼', bio: '夜里看片，白天补番。', avatar: '柴', lv: 6, following: 128, fans: '2.4万', likes: '18.6万' };