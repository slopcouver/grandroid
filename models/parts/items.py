"""The list of items: what each one is, how big, and where the size came from."""
from . import gear, room, people

EST = 'estimated'
OWN = 'our own model'

# id: (function, title, real size in mm (width, depth, height) or None, source, use,
#      posable parts, objects to measure, camera angle for its picture)
ITEMS = {
    'projector': dict(
        make=gear.make_projector, title='Small tube-shaped projector (HY300 type)', size=None,
        source='Measured from photos of a real one: the USB and HDMI sockets gave the scale (tube about 90 mm across), and three views '
               'together the length (141 mm, give or take 4). A manuals.plus listing gives 142 x 112 mm, which fits. The real one\'s '
               'brand name is left off.',
        use='Shows the projector on its table, aimed at the wall.',
        parts={'Projector_Body': 'turn on X to aim up or down', 'Projector_Stand': 'the whole projector', 'Projector_Lens': 'marker: where the light leaves'},
        view=(-38, 16)),
    'projector-remote': dict(
        make=gear.make_projector_remote, title='Projector\'s small remote', size=(38, 115, 15), source=EST,
        use='The plain remote used for the home screen.', parts={}, view=(-32, 48)),
    'wii-remote': dict(
        make=gear.make_wii_remote, title='Wii Remote', size=(36.2, 148, 30.8),
        source='Width and thickness from Wikipedia (36.2 x 30.8 mm). Length 148 mm is the figure we were given; Wikipedia says 147 mm.',
        use='The controller for the games.', parts={'WiiRemote': 'the whole remote', 'WiiRemote_Strap': 'optional wrist strap: an editable curve, hide or delete it',
        'WiiRemote_StrapSlider': 'goes with the strap', 'WiiRemote_Socket': 'marker: where the Nunchuk plugs in'},
        measure=['WiiRemote', 'WiiRemote_Buttons'], view=(-35, 42)),
    'nunchuk': dict(
        make=gear.make_nunchuk, title='Nunchuk', size=(38, 113, 37), source='Wikipedia: 113 x 38 x 37 mm, cable 1 to 1.2 m. Curves of the body are estimated.',
        use='Second-hand controller that plugs into the Wii Remote.',
        parts={'Nunchuk_Stick': 'tilts', 'Nunchuk_Plug': 'move it and the end of the cable follows', 'Nunchuk_Cable': 'editable curve'},
        measure=['Nunchuk', 'Nunchuk_Stick'], view=(-32, 40)),
    'balance-board': dict(
        make=gear.make_balance_board, title='Wii Balance Board', size=(511, 316, 53.2),
        source='Shape measured from a product picture, without the logos. The size is the one we were given; no maker\'s page confirmed it. A museum listing (about 20 x 12 3/4 x 2 1/8 inches) and a spec page (500 x 320 x 50 mm) are close. '
               'The power button faces away from the television, as in the maker\'s set-up page.',
        use='To stand on for the balance games.', parts={'BalanceBoard_LeftFoot': 'marker: middle of left pad', 'BalanceBoard_RightFoot': 'marker: middle of right pad'},
        view=(-32, 34)),
    'tablet': dict(make=gear.make_tablet, title='Plain tablet', size=(248.6, 179.5, 8.3), source=EST + ' (a typical 11-inch tablet)',
                   use='To show a tablet next to the projector.', parts={'Tablet_Screen': 'swap the picture in the material "Tablet screen"'}, view=(-28, 46)),
    'phone': dict(make=gear.make_phone, title='Plain phone', size=(71.5, 147.6, 9.1), source=EST + ' (a typical phone)',
                  use='To show a phone in the picture.', parts={'Phone_Screen': 'swap the picture in the material "Phone screen"'}, view=(-28, 46)),
    'screen': dict(make=gear.make_screen, title='Projected picture', size=(1771, 0, 996), source='An 80-inch 16:9 picture, chosen by us',
                   use='The picture on the wall.', parts={'Screen': 'swap the picture in the material "Screen picture"'}, view=(-24, 6)),
    'light-beam': dict(make=gear.make_light_beam, title='Soft light beam', size=None, source='Made to fit the picture; 2.2 m throw is ' + EST,
                       use='Shows that the picture comes from the projector.', parts={}, view=(-60, 16)),
    'wall-back': dict(make=room.make_wall_back, title='Picture wall', size=(4400, 116, 2500), source='chosen by us', use='Half of the cut-away corner.', parts={}, view=(-28, 12)),
    'wall-side': dict(make=room.make_wall_side, title='Side wall', size=(4600, 116, 2500), source='chosen by us', use='Half of the cut-away corner.', parts={}, view=(-28, 12)),
    'floor': dict(make=room.make_floor, title='Wooden floor', size=(4500, 4700, 81), source='chosen by us', use='Floor of the room.', parts={}, view=(-28, 34)),
    'armchair': dict(make=room.make_armchair, title='Mustard armchair', size=None, source=EST, use='Where the player sits.', parts={'Armchair_Cushion': 'seat cushion', 'Armchair_Pillow': 'loose pillow, optional'}, view=(-32, 18)),
    'second-chair': dict(make=room.make_second_chair, title='Second chair', size=None, source=EST, use='A seat for company.', parts={'SecondChair_Seat': 'cushion', 'SecondChair_Back': 'cushion'}, view=(-32, 18)),
    'side-table': dict(make=room.make_side_table, title='Side table with a small cloth', size=None, source=EST, use='Where the projector stands.', parts={'SideTable_Cloth': 'optional'}, view=(-30, 22)),
    'lamp': dict(make=room.make_lamp, title='Floor lamp', size=None, source=EST, use='Warm light in the corner.', parts={'Lamp_LightSpot': 'marker: put a light here'}, view=(-30, 6)),
    'rug': dict(make=room.make_rug, title='Oval rug', size=None, source=EST, use='Warms up the floor.', parts={}, view=(-25, 36)),
    'plant': dict(make=room.make_plant, title='Pot plant', size=None, source=EST, use='Something green.', parts={}, view=(-30, 10)),
    'picture-frames': dict(make=room.make_picture_frames, title='Three picture frames', size=None, source=EST, use='Our own little landscapes for the wall.',
                           parts={'Frame_A': 'move', 'Frame_B': 'move', 'Frame_C': 'move'}, view=(-22, 5)),
    'window': dict(make=room.make_window, title='Window with curtains', size=None, source=EST, use='Daylight.', parts={'Window_Curtain_L': 'move', 'Window_Curtain_R': 'move'}, view=(-24, 5)),
    'wool-ball': dict(make=room.make_wool_ball, title='Ball of wool', size=None, source=EST, use='A friendly touch, and a nod to our bowling game.', parts={}, view=(-30, 28)),
    'mug': dict(make=room.make_mug, title='Mug of tea', size=None, source=EST, use='A friendly touch.', parts={}, view=(-24, 24)),
}
_LIMBS = {f'{p}_{s}': d for s in 'LR' for p, d in dict(
    UpperArm='shoulder', LowerArm='elbow', Hand='wrist', UpperLeg='hip', LowerLeg='knee', Foot='ankle').items()}
for _id, _fn, _t in (('knitter', people.make_knitter, 'Robot character with a bun and cardigan'),
                     ('whittler', people.make_whittler, 'Robot character with a flat cap and moustache')):
    _n = _id.capitalize()
    ITEMS[_id] = dict(make=_fn, title=_t, size=None, source='chosen by us, to fit the armchair',
                      use='Stands in for a person: sits, stands on the board, holds a remote.',
                      parts={f'{_n}_Hips': 'lean or lift the whole body', f'{_n}_Body': 'lean the upper body', f'{_n}_Head': 'neck',
                             **{f'{_n}_{k}': v for k, v in _LIMBS.items()}, f'{_n}_Hold_L': 'marker: attach things held here', f'{_n}_Hold_R': 'marker: attach things held here'},
                      view=(-24, 6))
COLLECTION = {}      # id -> collection name, filled in when built
