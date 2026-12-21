#!/usr/bin/env python3
"""Генерирует ru_ru.json и en_us.json. Запуск: python3 tools/gen_lang.py"""
import json, os
ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
OUT = os.path.join(ROOT, 'src/main/resources/assets/ponyrpg/lang')

T = {}
def t(key, ru, en): T[key] = (ru, en)

# клавиши
t('key.categories.ponyrpg', 'Pony RPG', 'Pony RPG')
t('key.ponyrpg.stats', 'Таблица прокачки', 'Stats screen')
t('key.ponyrpg.ability', 'Активная способность (кирин)', 'Active ability (kirin)')
t('key.ponyrpg.forms', 'Таблица обликов (чейнджлинг)', 'Forms screen (changeling)')
t('key.ponyrpg.cast', 'Колдовать / способность облика', 'Cast spell / form ability')
t('key.ponyrpg.next_spell', 'Следующее заклинание', 'Next spell')

# характеристики
t('stat.ponyrpg.strength', 'Сила', 'Strength')
t('stat.ponyrpg.agility', 'Ловкость', 'Agility')
t('stat.ponyrpg.magic', 'Магия', 'Magic')
t('stat.ponyrpg.charisma', 'Харизма', 'Charisma')
t('stat.ponyrpg.strength.bonus', 'Урон +%s, скорость добычи +%s', 'Damage +%s, mining speed +%s')
t('stat.ponyrpg.agility.bonus', 'Бег +%s', 'Sprint +%s')
t('stat.ponyrpg.agility.bonus_fly', 'Бег +%s, скорость полёта %s', 'Sprint +%s, flight speed %s')
t('stat.ponyrpg.magic.bonus', 'Заклинания +%s, перезарядка -%s', 'Spells +%s, cooldown -%s')
t('stat.ponyrpg.magic.none', 'Заклинания только у единорогов', 'Spells are for unicorns only')
t('stat.ponyrpg.magic.forms', 'Открывает облики и способности', 'Unlocks forms and abilities')
t('stat.ponyrpg.charisma.bonus', 'Скидка у торговцев %s', 'Trader discount %s')

# расы
R = {
 'earth_pony': ('Земной пони', 'Earth Pony',
   'Сила 3, ловкость 1, магия 2 (выше 2 не растёт). Крепкая и выносливая. Заклинаниями не владеет.',
   'Strength 3, agility 1, magic 2 (capped at 2). Sturdy and tough. Cannot use spells.',
   'Высокая сила. Магия не растёт выше 2.', 'High strength. Magic is capped at 2.'),
 'pegasus': ('Пегас', 'Pegasus',
   'Сила 2, ловкость 3, магия 2 (выше 2 не растёт). Умеет летать: двойное нажатие прыжка включает динамический полёт с инерцией и выносливостью.',
   'Strength 2, agility 3, magic 2 (capped at 2). Can fly: double-tap jump for dynamic flight with inertia and stamina.',
   'Динамический полёт (двойной прыжок). Магия не выше 2.', 'Dynamic flight (double jump). Magic capped at 2.'),
 'unicorn': ('Единорог', 'Unicorn',
   'Сила 1 (выше не растёт), ловкость 2, магия 3. Единственная раса, владеющая заклинаниями (R — колдовать, V — следующее): магия до 25 открывает новые.',
   'Strength 1 (capped), agility 2, magic 3. The only race that can cast spells (R - cast, V - next): magic up to 25 unlocks new ones.',
   'Единственные маги: заклинания на R. Сила не выше 1.', 'The only mages: spells on R. Strength capped at 1.'),
 'griffon': ('Грифон', 'Griffon',
   'Сила 3, ловкость 2, магия 2 (выше 2 не растёт). Крупнее остальных, +5 сердец со старта и динамический полёт (двойной прыжок).',
   'Strength 3, agility 2, magic 2 (capped at 2). Larger than the others, +5 hearts from the start and dynamic flight (double jump).',
   'Крупный, +5 сердец, умеет летать. Магия не выше 2.', 'Large, +5 hearts, can fly. Magic capped at 2.'),
 'kirin': ('Кирин', 'Kirin',
   'Сила 1, ловкость 2, магия 2. Красный гребень-рог, длинная пышная грива и хвост-«пламя». Пассивно: враждебные мобы замечают вас на несколько блоков позже. Активно (K): шкала ярости копится от получаемого и наносимого урона; при заполнении — огненный взрыв в 3 блоках (отбрасывание без урона, поджог земли), 2 секунды бессмертия, затем 10 секунд персонаж сам бьёт всех рядом.',
   'Strength 1, agility 2, magic 2. Passive: hostile mobs notice you a few blocks later. Active (K): the rage gauge fills as you deal and take damage; when full - a fire blast within 3 blocks (knockback without damage, ignites the ground), 2 seconds of immortality, then for 10 seconds your character attacks everything nearby on its own.',
   'Мобы замечают позже. Ярость на K: взрыв, 2 с бессмертия, 10 с берсерка.', 'Mobs notice you later. Rage on K: blast, 2 s immortality, 10 s berserk.'),
 'changeling': ('Чейнджлинг', 'Changeling',
   'Сила 1, ловкость 1, магия 3. Летает медленнее пегаса. Клавиша M — таблица обликов: мобы и игроки, бывавшие в мире; облики открываются уровнями. Облик даёт плюсы и минусы моба (рыбы дышат только в воде, хранитель слеп, но «слышит» шум) и способность на R (ведьма — круговое меню зелий, хранитель — звуковая волна).',
   'Strength 1, agility 1, magic 3. Flies slower than a pegasus. Press M for the forms table: mobs and players who have been in the world; forms unlock with levels. A form grants the mob\'s pros and cons (fish breathe only in water, the warden is blind but "hears" noise) and an ability on R (witch - radial potion menu, warden - sonic boom).',
   'Летает, превращается (M), у облика есть плюсы, минусы и способность на R.', 'Flies, shapeshifts (M); forms bring pros, cons and an ability on R.'),
}
for k, (rn, en, rd, ed, rs, es) in R.items():
    t('race.ponyrpg.' + k, rn, en)
    t('race.ponyrpg.%s.desc' % k, rd, ed)
    t('race.ponyrpg.%s.short' % k, rs, es)

# заклинания (только единороги)
S = {
 'beam': ('Магический луч', 'Magic Beam',
   'Непрерывный луч из рога, следует за направлением взгляда. R — включить, ещё раз R — выключить. Цвет магии зависит от цвета шерсти.',
   'A continuous beam from your horn that follows your gaze. R - turn on, R again - turn off. Its color comes from your coat.'),
 'heal': ('Исцеление', 'Heal', 'Лечит вас.', 'Heals you.'),
 'shot': ('Магический выстрел', 'Magic Shot', 'Короткий луч магии летит по взгляду. Два заряда, восстанавливаются по одному. Цвет — от цвета шерсти.', 'A short beam of magic flies where you look. Two charges, recharging one at a time. Color comes from your coat.'),
 'blink': ('Телепорт', 'Blink', 'Короткий прыжок по линии взгляда.', 'A short teleport along your line of sight.'),
 'frost': ('Ледяная волна', 'Frost Nova', 'Замораживает и замедляет врагов вокруг.', 'Freezes and slows nearby enemies.'),
 'lightning': ('Молния', 'Lightning', 'Бьёт молнией туда, куда вы смотрите.', 'Calls lightning where you look.'),
 'shield': ('Магический щит', 'Arcane Shield', 'Поглощение урона и сопротивление.', 'Absorption and resistance.'),
 'meteor': ('Метеоритный дождь', 'Meteor Shower', 'Серия огненных взрывов по области.', 'A series of fiery blasts over an area.'),
}
for k, (rn, en, rd, ed) in S.items():
    t('spell.ponyrpg.' + k, rn, en)
    t('spell.ponyrpg.%s.desc' % k, rd, ed)

t('entity.ponyrpg.magic_shot', 'Магический выстрел', 'Magic Shot')

# способности обликов
A = {
 'witch': ('Бросок зелья', 'Potion throw'), 'warden': ('Звуковая волна', 'Sonic boom'),
 'blaze': ('Огненный шарик', 'Fire charge'), 'ghast': ('Огненный шар', 'Fireball'),
 'arrow': ('Выстрел стрелой', 'Arrow shot'), 'teleport': ('Телепорт эндермена', 'Enderman teleport'),
 'fangs': ('Клыки', 'Evoker fangs'), 'shulker': ('Снаряд шалкера', 'Shulker bullet'),
 'spit': ('Плевок', 'Spit'), 'snowball': ('Снежок', 'Snowball'), 'egg': ('Снести яйцо', 'Lay an egg'),
 'skull': ('Череп иссушителя', 'Wither skull'), 'roar': ('Рёв', 'Roar'),
}
for k, (rn, en) in A.items():
    t('ability.ponyrpg.' + k, rn, en)

# зелья ведьмы
P = [('Вред', 'Harming'), ('Яд', 'Poison'), ('Замедление', 'Slowness'), ('Слабость', 'Weakness'),
     ('Исцеление', 'Healing'), ('Регенерация', 'Regeneration'), ('Скорость', 'Swiftness'), ('Огнестойкость', 'Fire resistance')]
for i, (rn, en) in enumerate(P):
    t('witch.ponyrpg.potion.%d' % i, rn, en)

# сообщения
t('msg.ponyrpg.levelup', '%s: уровень %s!', '%s: level %s!')
t('msg.ponyrpg.spell_learned', 'Вы выучили заклинание: %s', 'You learned a spell: %s')
t('msg.ponyrpg.flight_faster', 'Вы стали летать быстрее!', 'You fly faster now!')
t('msg.ponyrpg.welcome', 'Добро пожаловать! Ваша раса: %s.', 'Welcome! Your race: %s.')
t('msg.ponyrpg.no_spells', 'Вы ещё не знаете заклинаний.', 'You do not know any spells yet.')
t('msg.ponyrpg.no_magic', 'Заклинаниями владеют только единороги.', 'Only unicorns can use spells.')
t('msg.ponyrpg.form_locked', 'Облик закрыт: нужно %s %s', 'Form locked: requires %s %s')
t('msg.ponyrpg.form_reverted', 'Вы вернули свой облик.', 'You returned to your own form.')
t('msg.ponyrpg.form_changed', 'Вы превратились!', 'You transformed!')
t('msg.ponyrpg.form_no_ability', 'У этого облика нет активной способности.', 'This form has no active ability.')
t('msg.ponyrpg.witch_choose', 'Выберите зелье: Shift+R.', 'Choose a potion: Shift+R.')
t('msg.ponyrpg.witch_ready', 'Зелье «%s»: бросков — %s. Бросайте на R.', 'Potion "%s": %s throws. Throw it with R.')
t('msg.ponyrpg.need_target', 'Нужна цель в прицеле.', 'You need a target in your sights.')
t('msg.ponyrpg.dialog_cooldown', 'Он пока не готов говорить об этом снова.', 'They are not ready to talk about this again yet.')
t('msg.ponyrpg.rage_ready', 'Ярость готова! Нажмите K.', 'Rage is ready! Press K.')
t('msg.ponyrpg.rage_not_ready', 'Шкала ярости ещё не заполнена.', 'The rage gauge is not full yet.')
t('msg.ponyrpg.rage_started', 'ЯРОСТЬ! Вы не контролируете себя!', 'RAGE! You have lost control!')
t('msg.ponyrpg.too_tired', 'Слишком устали для полёта.', 'Too tired to fly.')
t('msg.ponyrpg.no_ability', 'У вашей расы нет активной способности на эту клавишу.', 'Your race has no active ability on this key.')
t('msg.ponyrpg.not_changeling', 'Превращаться умеют только чейнджлинги.', 'Only changelings can shapeshift.')
t('msg.ponyrpg.no_charges', 'Заряды закончились — подождите.', 'Out of charges - wait to recharge.')

# команды
t('cmd.ponyrpg.fail', 'Не удалось: персонаж не создан или неверная характеристика.', 'Failed: character not created or unknown stat.')
t('cmd.ponyrpg.setlevel', '%s: уровень установлен на %s.', '%s: level set to %s.')
t('cmd.ponyrpg.reset', 'Персонаж сброшен — откроется редактор.', 'Character reset - the editor will open.')
t('cmd.ponyrpg.add', '%s: уровень %s (+%s).', '%s: level %s (+%s).')
t('cmd.ponyrpg.add_all', 'Все характеристики повышены (запрошено +%s), в пределах расы.', 'All stats raised (requested +%s), within racial caps.')
t('cmd.ponyrpg.add_maxed', '%s уже на пределе расы (%s).', '%s is already at the racial cap (%s).')
t('cmd.ponyrpg.max', 'Все характеристики — на пределе расы.', 'All stats set to the racial cap.')

# экраны
t('screen.ponyrpg.close', 'Закрыть', 'Close')
t('screen.ponyrpg.stats.title', 'Характеристики', 'Stats')
t('screen.ponyrpg.stats.level', 'Ур. %s/%s', 'Lv. %s/%s')
t('screen.ponyrpg.stats.maxed', 'МАКС', 'MAX')
t('screen.ponyrpg.potion_wheel', 'Зелья', 'Potions')
t('screen.ponyrpg.potion_wheel.hint', 'Выберите зелье (3 броска)', 'Choose a potion (3 throws)')
t('screen.ponyrpg.editor.title', 'Создание персонажа', 'Character creation')
t('screen.ponyrpg.editor.subtitle', 'Выберите расу, пол и внешность', 'Choose your race, gender and looks')
t('screen.ponyrpg.editor.rotate_hint', 'Тяните мышью — вращать, колесо — масштаб', 'Drag to rotate, wheel to zoom')
t('screen.ponyrpg.editor.random', 'Случайно', 'Randomize')
t('screen.ponyrpg.editor.confirm', 'Начать приключение', 'Begin adventure')
t('screen.ponyrpg.editor.tab.0', 'Шерсть', 'Coat')
t('screen.ponyrpg.editor.tab.1', 'Грива', 'Mane')
t('screen.ponyrpg.editor.tab.2', 'Полосы', 'Stripes')
t('screen.ponyrpg.editor.tab.3', 'Глаза', 'Eyes')
t('screen.ponyrpg.editor.channel.0', 'Красный: %s', 'Red: %s')
t('screen.ponyrpg.editor.channel.1', 'Зелёный: %s', 'Green: %s')
t('screen.ponyrpg.editor.channel.2', 'Синий: %s', 'Blue: %s')
t('screen.ponyrpg.editor.mane_style', 'Грива %s', 'Mane %s')
t('screen.ponyrpg.editor.tail_style', 'Хвост %s', 'Tail %s')
t('screen.ponyrpg.editor.eye_style', 'Глаза %s', 'Eyes %s')
t('screen.ponyrpg.editor.mark', 'Метка: %s', 'Mark: %s')
t('screen.ponyrpg.editor.none', 'нет', 'none')
t('screen.ponyrpg.editor.accessory', 'Акс.: %s', 'Acc.: %s')
t('screen.ponyrpg.editor.accessory.0', 'нет', 'none')
t('screen.ponyrpg.editor.accessory.1', 'шляпа', 'hat')
t('screen.ponyrpg.editor.accessory.2', 'бант', 'bow')
t('gender.ponyrpg.male', 'Жеребец', 'Stallion')
t('gender.ponyrpg.female', 'Кобылка', 'Mare')
t('screen.ponyrpg.forms.title', 'Облик чейнджлинга', 'Changeling form')
t('screen.ponyrpg.forms.search', 'Поиск...', 'Search...')
t('screen.ponyrpg.forms.revert', 'Свой облик', 'Own form')
t('screen.ponyrpg.forms.count', 'Открыто: %s из %s', 'Unlocked: %s of %s')
t('screen.ponyrpg.dialog.title', 'Диалог', 'Dialogue')
t('screen.ponyrpg.dialog.need', '(Харизма %s)', '(Charisma %s)')
t('screen.ponyrpg.dialog.locked', 'Нужна %s %s', 'Requires %s %s')
t('screen.ponyrpg.dialog.leave', 'Уйти', 'Leave')
t('screen.ponyrpg.dialog.charisma', 'Ваша харизма: %s', 'Your charisma: %s')

# диалоги
t('dialog.ponyrpg.greeting', 'Собеседник смотрит на вас с интересом.', 'The villager looks at you with interest.')
t('dialog.ponyrpg.option.greet', 'Поздороваться', 'Say hello')
t('dialog.ponyrpg.option.rumors', 'Расспросить о слухах', 'Ask about rumors')
t('dialog.ponyrpg.option.discount', 'Попросить скидку для всей деревни', 'Ask for a village-wide discount')
t('dialog.ponyrpg.option.favor', 'Попросить об одолжении', 'Ask for a favor')
t('dialog.ponyrpg.option.secret', 'Убедить поделиться секретом', 'Persuade them to share a secret')
for k, (a1, a2, b1, b2) in {
 'greet': ('Добрый день! Рад вас видеть.', 'О, привет! Давно вас не было.', 'Good day! Glad to see you.', 'Oh, hello! It has been a while.'),
 'rumors': ('Говорят, в пещерах за холмом видели странные огни...', 'Слышал, что торговцы платят щедрее тем, кого любят.', 'They say strange lights were seen in the caves beyond the hill...', 'I heard traders pay better to those they like.'),
 'discount': ('Для вас — особые цены! Передам всем в деревне.', 'Вы нам как родной. Скажу остальным, чтобы не ломили цену.', 'Special prices for you! I will tell the whole village.', 'You are family to us. I will tell the others not to overcharge you.'),
 'favor': ('Вот, возьмите, пригодится в дороге.', 'Что ж, для хорошего друга не жалко.', 'Here, take this, it will help on the road.', 'Well, nothing is too much for a good friend.'),
 'secret': ('Только вам... Вот, что я прятал на чёрный день.', 'Вы убедительны. Ладно, держите — но тсс!', 'Only for you... Here is what I kept for a rainy day.', 'You are persuasive. Fine, take it - but hush!'),
}.items():
    t('dialog.ponyrpg.reply.%s.1' % k, a1, b1)
    t('dialog.ponyrpg.reply.%s.2' % k, a2, b2)

# HUD
t('hud.ponyrpg.rage', 'Ярость', 'Rage')
t('hud.ponyrpg.rage_ready', 'Ярость — нажмите %s!', 'Rage - press %s!')
t('hud.ponyrpg.rage_active', 'ЯРОСТЬ!', 'RAGE!')
t('hud.ponyrpg.stamina', 'Выносливость', 'Stamina')
t('hud.ponyrpg.spell_cd', '%s: %s с', '%s: %s s')
t('hud.ponyrpg.spell_ready', '[%s] %s', '[%s] %s')
t('hud.ponyrpg.shot_charges', '[%s] %s ×%s/%s', '[%s] %s x%s/%s')
t('hud.ponyrpg.witch', '[%s] Зелье «%s» ×%s', '[%s] Potion "%s" x%s')
t('hud.ponyrpg.witch_choose', '[Shift+%s] Выбрать зелье', '[Shift+%s] Choose a potion')
t('hud.ponyrpg.beam_on', '[%s] Луч включён — нажать, чтобы выключить', '[%s] Beam active - press to stop')

if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True)
    for idx, name in ((0, 'ru_ru.json'), (1, 'en_us.json')):
        with open(os.path.join(OUT, name), 'w', encoding='utf-8') as f:
            json.dump({k: v[idx] for k, v in T.items()}, f, ensure_ascii=False, indent=2)
            f.write('\n')
    print('OK: %d ключей' % len(T))
