<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/images/logo-white.png">
    <img src="docs/images/logo.png" alt="Create: Aerospace Engineering" width="420">
  </picture>
</p>

# Create: Aerospace Engineering

[English](README.md) | **日本語**

発射台からロケットを打ち上げ、人工衛星を軌道に乗せ、地上管制コンソールで衛星を探して操作し、夜空を横切る様子を眺める [Create](https://modrinth.com/mod/create) のアドオンです。すべて通常のワールドで起こり、宇宙へ行くことはありません。

Minecraft **1.21.1**、NeoForge、Java **21**。導入に必要なMODと任意連携は[配布案内](dist/README.md)にあります。

- **必須**：Minecraft 1.21.1、NeoForge 21.1.228以上、Create 6.0.10以上。
- **任意**：Create: Refinery 'n' Reactors 0.1.0以上（ロケット燃料）、Create: Frontier Science 0.23.4以上（クリーンルーム・アンテナの給電・CFS部品のレシピ・共通制御コンピュータの「人工衛星」アプリ。これより古いCFSとは一緒に起動できません）、Create: CosmonauticsとCFS（惑星探査機）、Applied Energistics 2 19系（ME中継衛星・MEストレージバス）、JEI 19系（衛星組立のレシピ表示）。どれも無くてもCAEは単体で起動します。

| 目的 | 入口 |
| --- | --- |
| 使い方・数値・製法 | [仕様の案内](docs/README.md) |
| 導入・最新JAR・任意連携 | [配布案内](dist/README.md) |
| 他のMODから人工衛星やロケットを足す | [外部MOD向けAPI](docs/api.md) |
| 変更された機能 | [変更履歴](CHANGELOG.md) |

![発射台に立てた高さ60 mの標準ロケット](docs/images/rocket-60m.jpg)

![衛星写真（4,096×4,096ブロックを1ブロック／画素まで拡大）](docs/images/satellite-photo-wide.jpg)

## 主な機能

- **発射台とロケット**。発射台に燃料（溶岩、`#c:fuel`・`#c:diesel`、Refinery 'n' Reactorsのナフサ・メタノール・低硫黄ディーゼル・水素）を最大8000 mB入れ、ロケットを立てて人工衛星を積み、レッドストーン信号で打ち上げます。ペイロードには重さ、ロケットには最大積載量があり、標準ロケット（高さ60 m・1000 kg）には500 kgの人工衛星を2機積めます。1機に何人かで積めば、それぞれが自分の衛星の持ち主になります。[打ち上げ](docs/launch.md)
- **H3ロケット**。JAXA・三菱重工業のH3を実寸大（1ブロック＝1 m）で、実際に飛んだ30S・22S・24Wの3形態で再現しています。蒸気の雲、SRB-3の炎と白煙、LE-9の水素の炎、SRB-3とフェアリングの分離を描きます。[H3ロケット](docs/launch.md#h3ロケットh3_30sh3_22sh3_24w)
- **ファルコン9**。SpaceXのFalcon 9を実寸大（70 m）で再現しています。衛星を放出すると第1段が反転してブーストバックし、グリッドフィンを開いて降り、着陸脚を出して発射した発射台に着陸します。整備ガントリーで整備し、発射台に燃料を補給すれば再び飛べます。30%は帰ってこず、10%は着陸に失敗します。[ファルコン9](docs/launch.md#ファルコン9falcon_9)
- **人工衛星と軌道**。衛星は打ち上げた経度の赤道上の静止軌道に入ります。高度（4段階）と軌道傾斜角（0・30・55・90度）を変えると空を横切るようになり、変えても真下の地点は保たれます。ワールドは1度＝1000ブロックの地球の地図です。[軌道と座標](docs/orbit.md)
- **地上管制コンソール**。上面のボタンで衛星を選び、モード・高度・傾斜角を変えます。画面に緯度経度と真下のブロック座標が出て、マップでは雲の流れる1面8×8マスの小さな立方体の地球に、衛星を点、軌道を円で、軌道ごとの色で表示します。百機を超えても見やすいよう同じ軌道は1本の円にまとめ、点や一覧のクリックで衛星を選べます。操作できるのは持ち主とOPだけで、ディスプレイリンクにも出せます。[地上管制コンソール](docs/ground-console.md) · [衛星マップ](docs/map.md)
- **再突入・放棄・打ち上げの失敗**。カバーの下の再突入ボタンで、衛星は1分かけて降りてコンソールの上空で火球になって燃え尽きます（昼も見えます）。放棄した衛星はデブリになり、低い軌道のものは数日後に自然に落ちます。打ち上げはまれに（3%）失敗します。[放棄と再突入](docs/orbit.md#放棄と再突入) · [打ち上げの失敗](docs/launch.md#打ち上げの失敗)
- **衛星中継と衛星写真**。通信衛星を打ち上げ、拠点ごとに大型衛星パラボラアンテナを同じ衛星に合わせると、27スロットの共有在庫でアイテムを遠くの拠点へ中継できます（AE2のMEストレージバスやホッパーで出し入れ）。通信衛星の持ち主は、地上管制のマップからコンソールを中心に4,096×4,096ブロックの地表を撮影できます（ゲームルール `caeSatellitePhotos` で止められます）。大型アンテナはFrontier Scienceから移したもので、以前の登録IDを引き継ぎます。[衛星中継と衛星写真](docs/satellite-relay.md)
- **GPS衛星・ME中継衛星・惑星探査機**。3×3の衛星組立台を16 RPM以上で回すと、4本のアームがGPS衛星の部品を1個ずつ取り付けます。地平線より上にGPS衛星が4機あれば、大型衛星パラボラアンテナに使ったGPS受信機がブロック座標を表示します。AE2があればME中継衛星も作れます。Create: Frontier Science 0.23.4以降とCreate: Cosmonauticsがあれば、惑星探査機が別の天体へ飛び、Frontier Scienceの超大型アンテナへ地表の画像を送ります。0.1.23でFrontier Scienceから移したもので、既存のワールドでもそのまま使えます。[GPS衛星・ME中継衛星・惑星探査機](docs/spacecraft.md)
- **夜空**。地平線の上にいる衛星が、立っている場所から見た方向に光る点として流れます。静止衛星は1か所にとどまります。[夜空](docs/orbit.md#夜空)
- **共通制御コンピュータ**。[Create: Frontier Science](https://github.com/Chemi-Create-Team/Create-Frontier-Science) 0.23.4以降があると、コンソールの操作とマップを液晶ディスプレイボードのアプリ「人工衛星」から、つないだパラボラアンテナ経由で使えます。導入は任意です。マップの点のクリックで衛星を選べ、液晶ごとの表示が再起動後も残ります。Cosmonauticsもあれば「惑星探査機」アプリも出ます。[共通制御コンピュータ](docs/control-computer.md)
- **外部MOD向けAPI**。他のMODは自分のアイテムを人工衛星（ペイロード）やロケットとして登録し、衛星の位置とデータを読んでGPSや通信の中継を作れます。依存は双方とも任意です。[外部MOD向けAPI](docs/api.md)

## ビルド

```bash
./gradlew build
./gradlew runGameTestServer
```

`build/libs/` にJARができます。配布用のJARとハッシュは `dist/` にあります。開発時は [AGENTS.md](AGENTS.md) を参照してください。

## クレジット

立方体の地球の陸地は、パブリックドメインの [Natural Earth](https://www.naturalearthdata.com/) 1:50m の陸地・湖データから作っています。
