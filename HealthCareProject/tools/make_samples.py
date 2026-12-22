# -*- coding: utf-8 -*-
"""
시연·시험용 합성 사진 생성기.

실제 인물 사진 대신, 관절 각도를 지정해 직접 그린 측면 마네킹 그림을 만든다.
(저작권·초상권 문제가 없도록 프로젝트에는 이 스크립트로 만든 그림만 넣는다.)

처리 순서:
  1) 관절 각도 → 순기구학으로 관절 좌표 계산 (squat, pushup)
  2) 관절 좌표 → 사람 모양으로 그리기 (draw_person)
  3) 사진처럼 보이도록 살짝 흐리게 하고 잡음을 더하기 (finish)
     ※ 선이 또렷한 만화풍 그림은 YOLO Pose가 사람으로 인식하지 못하는 경우가 많아,
        카메라로 찍은 사진과 비슷한 질감을 주기 위한 단계다.

사용법:
    python tools/make_samples.py [출력 폴더]      # 기본 출력 폴더: samples
필요 패키지: Pillow, numpy
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

W, H = 1280, 960          # 그릴 때 쓰는 좌표계의 크기
SS = 2                    # 가장자리를 부드럽게 하기 위한 확대 배율(슈퍼샘플링)
OUT_W, OUT_H = 960, 720   # 저장하는 그림의 크기
BLUR = 2.2                # 저장 크기 기준 가우시안 흐림 반경
NOISE = 8.0               # 밝기 잡음의 표준편차
GROUND_Y = 820            # 발이 닿는 바닥의 y 좌표

SKIN = (226, 176, 144)
HAIR = (46, 34, 30)
SHOE = (244, 244, 246)
SOLE = (70, 70, 76)
BLUE = (44, 112, 196)
RED = (200, 70, 62)
SHORTS = (40, 42, 52)

# 신체 분절 길이(px)
SHIN, THIGH, TORSO = 190.0, 190.0, 230.0
UPPER_ARM, FOREARM = 128.0, 118.0
NECK, HEAD = 40.0, 58.0


def polar(p, length, theta, facing=1):
    """점 p에서 '위쪽(0°)에서 바라보는 방향(facing)으로 theta만큼 기운' 방향으로 length만큼 떨어진 점."""
    r = math.radians(theta)
    return (p[0] + length * math.sin(r) * facing, p[1] - length * math.cos(r))


def between(a, b, t):
    """a에서 b 쪽으로 t(0~1)만큼 간 점."""
    return (a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t)


def shade(color, k):
    """색을 k배 밝기로 바꾼다."""
    return tuple(max(0, min(255, int(round(v * k)))) for v in color)


def angle(a, b, c):
    """세 점 a-b-c가 이루는 각도(꼭짓점 b, 도)."""
    v1 = (a[0] - b[0], a[1] - b[1])
    v2 = (c[0] - b[0], c[1] - b[1])
    d = math.hypot(*v1) * math.hypot(*v2)
    return math.degrees(math.acos(max(-1.0, min(1.0, (v1[0] * v2[0] + v1[1] * v2[1]) / d))))


class Pen:
    """확대 배율을 감춘 그리기 도우미."""

    def __init__(self, image):
        self.d = ImageDraw.Draw(image)

    def capsule(self, a, b, width, fill):
        """두 점을 잇는 둥근 막대(팔다리)를 그린다."""
        ax, ay, bx, by = a[0] * SS, a[1] * SS, b[0] * SS, b[1] * SS
        w = width * SS
        self.d.line([(ax, ay), (bx, by)], fill=fill, width=int(round(w)))
        r = w / 2.0
        for x, y in ((ax, ay), (bx, by)):
            self.d.ellipse([x - r, y - r, x + r, y + r], fill=fill)

    def ellipse(self, c, rx, ry, fill):
        self.d.ellipse([(c[0] - rx) * SS, (c[1] - ry) * SS, (c[0] + rx) * SS, (c[1] + ry) * SS], fill=fill)

    def polygon(self, points, fill):
        self.d.polygon([(x * SS, y * SS) for x, y in points], fill=fill)

    def line(self, a, b, fill, width):
        self.d.line([(a[0] * SS, a[1] * SS), (b[0] * SS, b[1] * SS)], fill=fill, width=int(round(width * SS)))


def background():
    """벽과 마룻바닥이 있는 빈 방을 그린다."""
    img = Image.new('RGB', (W * SS, H * SS))
    d = ImageDraw.Draw(img)
    horizon = (GROUND_Y - 170) * SS
    top, bottom = (238, 241, 245), (212, 218, 226)
    for y in range(horizon):
        t = y / float(horizon)
        d.line([(0, y), (W * SS, y)], fill=tuple(int(top[i] + (bottom[i] - top[i]) * t) for i in range(3)))
    near, far = (150, 122, 96), (182, 156, 128)
    for y in range(horizon, H * SS):
        t = (y - horizon) / float(H * SS - horizon)
        d.line([(0, y), (W * SS, y)], fill=tuple(int(far[i] + (near[i] - far[i]) * t) for i in range(3)))
    center = W * SS / 2.0
    for x in range(-2 * W * SS, 3 * W * SS, 170 * SS):
        d.line([(center + (x - center) * 0.45, horizon), (x, H * SS)], fill=(140, 112, 88), width=2 * SS)
    d.rectangle([0, horizon - 14 * SS, W * SS, horizon], fill=(248, 248, 246))
    d.line([(0, horizon), (W * SS, horizon)], fill=(120, 98, 80), width=2 * SS)
    return img


def draw_shadow(img, joints):
    """발밑 그림자를 그린다."""
    xs = [joints[k][0] for k in ('ankle', 'toe', 'hip', 'shoulder', 'wrist')]
    layer = Image.new('RGBA', img.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    y = (GROUND_Y + 6) * SS
    d.ellipse([(min(xs) - 50) * SS, y - 20 * SS, (max(xs) + 50) * SS, y + 20 * SS], fill=(0, 0, 0, 84))
    layer = layer.filter(ImageFilter.GaussianBlur(10 * SS))
    img.paste(Image.alpha_composite(img.convert('RGBA'), layer).convert('RGB'))


def draw_leg(pen, hip, knee, ankle, toe, shorts, skin, shoe):
    """허벅지(반바지), 정강이, 신발을 그린다."""
    pen.capsule(knee, ankle, 46, skin)
    pen.capsule(knee, between(knee, ankle, 0.42), 54, skin)
    pen.capsule(hip, knee, 60, skin)
    pen.capsule(hip, between(hip, knee, 0.56), 70, shorts)
    pen.capsule(between(ankle, knee, 0.14), ankle, 40, shade(shoe, 0.97))
    pen.capsule(ankle, toe, 36, shoe)
    if abs(toe[1] - ankle[1]) < 30:      # 발바닥이 바닥에 닿아 있을 때만 밑창을 그린다
        pen.line((ankle[0] + (ankle[0] - toe[0]) * 0.12, ankle[1] + 19), (toe[0], toe[1] + 19), SOLE, 6)


def draw_arm(pen, shoulder, elbow, wrist, sleeve, skin):
    """위팔(소매), 아래팔, 손을 그린다."""
    pen.capsule(elbow, wrist, 32, skin)
    pen.capsule(shoulder, elbow, 40, skin)
    pen.capsule(shoulder, between(shoulder, elbow, 0.62), 48, sleeve)
    hand = (wrist[0] + (wrist[0] - elbow[0]) * 0.16, wrist[1] + (wrist[1] - elbow[1]) * 0.16)
    pen.ellipse(hand, 21, 21, skin)


def draw_head(pen, head, facing):
    """머리카락, 얼굴, 귀, 눈, 코, 입을 그린다."""
    hx, hy = head
    pen.ellipse((hx - 9 * facing, hy - 9), 53, 58, HAIR)
    pen.ellipse((hx + 6 * facing, hy + 6), 45, 50, SKIN)
    pen.ellipse((hx - 14 * facing, hy - 24), 44, 34, HAIR)
    pen.ellipse((hx + 12 * facing, hy + 12), 38, 40, SKIN)
    pen.ellipse((hx - 10 * facing, hy + 8), 10, 15, shade(SKIN, 0.86))
    pen.polygon([(hx + 46 * facing, hy - 2), (hx + 62 * facing, hy + 16), (hx + 44 * facing, hy + 22)], SKIN)
    pen.ellipse((hx + 29 * facing, hy - 4), 5.5, 6.5, (34, 30, 30))
    pen.line((hx + 20 * facing, hy - 17), (hx + 38 * facing, hy - 19), HAIR, 4)
    pen.line((hx + 30 * facing, hy + 33), (hx + 45 * facing, hy + 31), (160, 80, 78), 4)


def draw_person(img, joints, facing=1, shirt=BLUE, shorts=SHORTS):
    """관절 좌표로 측면 인물을 그린다. 먼 쪽 팔다리 → 몸통·머리 → 가까운 쪽 팔다리 순으로 그린다."""
    draw_shadow(img, joints)
    pen = Pen(img)
    dx, dy = 18 * facing, -9

    def far(name):
        return (joints[name][0] + dx, joints[name][1] + dy)

    draw_leg(pen, far('hip'), far('knee'), far('ankle'), far('toe'),
             shade(shorts, 0.72), shade(SKIN, 0.80), shade(SHOE, 0.82))
    draw_arm(pen, far('shoulder'), far('elbow'), far('wrist'), shade(shirt, 0.72), shade(SKIN, 0.80))

    pen.capsule(joints['shoulder'], joints['neck'], 40, shade(SKIN, 0.94))
    pen.capsule(joints['shoulder'], joints['hip'], 108, shirt)
    pen.capsule(joints['hip'], between(joints['hip'], joints['shoulder'], 0.16), 108, shorts)
    draw_head(pen, joints['head'], facing)

    draw_leg(pen, joints['hip'], joints['knee'], joints['ankle'], joints['toe'], shorts, SKIN, SHOE)
    draw_arm(pen, joints['shoulder'], joints['elbow'], joints['wrist'], shade(shirt, 0.90), SKIN)


def squat(knee_angle, torso_lean, shin_lean=None, facing=1, ankle_x=560.0):
    """
    측면 스쿼트 자세의 관절 좌표를 계산한다.

    knee_angle: 엉덩이-무릎-발목 각도, torso_lean: 상체의 수직 대비 기울기,
    shin_lean: 정강이의 수직 대비 기울기(생략하면 무릎을 굽힌 정도에 맞춰 정한다).
    """
    if shin_lean is None:
        shin_lean = min(32.0, (180.0 - knee_angle) * 0.28)
    ankle = (ankle_x, GROUND_Y - 38.0)
    knee = polar(ankle, SHIN, shin_lean, facing)
    hip = polar(knee, THIGH, shin_lean + 180.0 + knee_angle, facing)
    shoulder = polar(hip, TORSO, torso_lean, facing)
    neck = polar(shoulder, NECK, torso_lean * 0.6, facing)
    head = polar(neck, HEAD, torso_lean * 0.35, facing)
    elbow = polar(shoulder, UPPER_ARM, 102.0, facing)
    wrist = polar(elbow, FOREARM, 84.0, facing)
    toe = (ankle[0] + 84.0 * facing, GROUND_Y - 20.0)
    return dict(ankle=ankle, knee=knee, hip=hip, shoulder=shoulder, neck=neck, head=head,
                elbow=elbow, wrist=wrist, toe=toe)


def pushup(elbow_angle, hip_offset=0.0, facing=1, wrist_x=860.0):
    """
    측면 푸시업 자세의 관절 좌표를 계산한다.

    elbow_angle: 어깨-팔꿈치-손목 각도(아래팔이 살짝 기울어 실제 각도는 4° 작다),
    hip_offset: 엉덩이가 어깨-발목 선에서 벗어난 거리(px, +는 아래로 처짐, -는 위로 들림).
    """
    wrist = (wrist_x, GROUND_Y - 22.0)
    elbow = polar(wrist, FOREARM, -4.0, facing)
    shoulder = polar(elbow, UPPER_ARM, 180.0 - elbow_angle, facing)
    body = TORSO + THIGH + SHIN
    ankle_y = GROUND_Y - 62.0
    ankle = (shoulder[0] - facing * math.sqrt(max(body ** 2 - (ankle_y - shoulder[1]) ** 2, 1.0)), ankle_y)
    on_line = between(shoulder, ankle, TORSO / body)
    ux, uy = (ankle[0] - shoulder[0]) / body, (ankle[1] - shoulder[1]) / body
    nx, ny = -uy, ux                      # 어깨-발목 선에 수직인 방향
    if ny < 0:                            # 항상 아래(y 증가)를 향하게 한다
        nx, ny = -nx, -ny
    hip = (on_line[0] + nx * hip_offset, on_line[1] + ny * hip_offset)
    knee = between(hip, ankle, 0.5)
    knee = (knee[0] + nx * hip_offset * 0.18, knee[1] + ny * hip_offset * 0.18)
    neck = polar(shoulder, NECK, 68.0, facing)
    head = polar(neck, HEAD, 74.0, facing)
    toe = (ankle[0] - 12.0 * facing, GROUND_Y - 16.0)
    return dict(ankle=ankle, knee=knee, hip=hip, shoulder=shoulder, neck=neck, head=head,
                elbow=elbow, wrist=wrist, toe=toe)


def truth(joints):
    """그림을 만들 때 사용한 실제 각도(도)를 계산한다."""
    def vertical(a, b):
        return math.degrees(math.atan2(abs(b[0] - a[0]), abs(b[1] - a[1])))

    return {
        'kneeAngle': round(angle(joints['hip'], joints['knee'], joints['ankle']), 1),
        'torsoLean': round(vertical(joints['hip'], joints['shoulder']), 1),
        'shinLean': round(vertical(joints['ankle'], joints['knee']), 1),
        'bodyLine': round(angle(joints['shoulder'], joints['hip'], joints['ankle']), 1),
        'elbowAngle': round(angle(joints['shoulder'], joints['elbow'], joints['wrist']), 1),
    }


def finish(img, seed, blur=None, noise=None):
    """저장 크기로 줄이고, 사진과 비슷한 질감이 되도록 흐림과 잡음을 더한다(seed가 같으면 결과도 같다)."""
    blur = BLUR if blur is None else blur
    noise = NOISE if noise is None else noise
    img = img.resize((OUT_W, OUT_H), Image.LANCZOS)
    if blur > 0:
        img = img.filter(ImageFilter.GaussianBlur(blur))
    if noise > 0:
        rng = np.random.RandomState(seed)
        pixels = np.asarray(img, dtype=np.float32) + rng.normal(0.0, noise, (OUT_H, OUT_W, 1))
        img = Image.fromarray(np.clip(pixels, 0, 255).astype('uint8'))
    return img


def compose(people):
    """people: (관절 좌표, 방향, 윗옷 색) 목록. 빈 목록이면 빈 방만 그린다."""
    img = background()
    for joints, facing, shirt in people:
        draw_person(img, joints, facing, shirt)
    return img


def specs():
    """파일 이름 → (운동 종류, 인물 목록, 잡음 seed, 설명)."""
    return {
        'squat_good.png': ('SQUAT', [(squat(80, 36), 1, BLUE)], 11, '기준에 맞는 스쿼트'),
        'squat_shallow.png': ('SQUAT', [(squat(142, 16), 1, BLUE)], 12, '덜 앉은 스쿼트'),
        'squat_lean.png': ('SQUAT', [(squat(84, 72), 1, BLUE)], 13, '상체를 과도하게 숙인 스쿼트'),
        'pushup_shallow.png': ('PUSHUP', [(pushup(150, 0), 1, BLUE)], 15, '팔을 덜 굽힌 푸시업'),
        'two_people.png': ('SQUAT', [(squat(84, 34, ankle_x=330.0), 1, BLUE),
                                     (squat(150, 12, ankle_x=930.0), 1, RED)], 16, '두 사람이 함께 찍힌 사진'),
        'empty_room.png': ('SQUAT', [], 17, '사람이 없는 사진'),
    }


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else 'samples'
    os.makedirs(out, exist_ok=True)
    info = {}
    for name, (exercise, people, seed, note) in specs().items():
        finish(compose(people), seed).save(os.path.join(out, name), optimize=True)
        scale = OUT_W / float(W)
        info[name] = {
            'exercise': exercise,
            'description': note,
            'people': [{'angles': truth(j),
                        'joints': {k: [round(v[0] * scale, 1), round(v[1] * scale, 1)] for k, v in j.items()}}
                       for j, _, _ in people],
        }
    with open(os.path.join(out, 'ground_truth.json'), 'w', encoding='utf-8') as f:
        json.dump(info, f, ensure_ascii=False, indent=1)
    print('generated %d images in %s' % (len(info), out))


if __name__ == '__main__':
    main()
